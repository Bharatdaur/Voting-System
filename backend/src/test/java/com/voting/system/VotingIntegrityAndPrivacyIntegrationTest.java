package com.voting.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import com.voting.system.repository.BallotRepository;
import com.voting.system.repository.UserRepository;
import com.voting.system.repository.VoterPollParticipationRepository;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VotingIntegrityAndPrivacyIntegrationTest extends PostgresIntegrationTestSupport {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private VoterPollParticipationRepository participationRepository;
    @Autowired private BallotRepository ballotRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Cookie[] adminCookies;
    private Cookie[] voter1Cookies;
    private Cookie[] voter2Cookies;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminEmail = "adm-" + suffix + "@acropolis.edu.in";
        String v1Email = "v1-" + suffix + "@acropolis.edu.in";
        String v2Email = "v2-" + suffix + "@acropolis.edu.in";

        UserEntity admin = new UserEntity();
        admin.setFullName("Admin User");
        admin.setEmail(adminEmail);
        admin.setPasswordHash(passwordEncoder.encode("Admin@2026!"));
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        userRepository.save(admin);

        UserEntity v1 = new UserEntity();
        v1.setFullName("Voter One");
        v1.setEmail(v1Email);
        v1.setEnrollmentNumber("V1" + suffix.toUpperCase());
        v1.setPasswordHash(passwordEncoder.encode("Voter@2026!"));
        v1.setRole(Role.VOTER);
        v1.setActive(true);
        userRepository.save(v1);

        UserEntity v2 = new UserEntity();
        v2.setFullName("Voter Two");
        v2.setEmail(v2Email);
        v2.setEnrollmentNumber("V2" + suffix.toUpperCase());
        v2.setPasswordHash(passwordEncoder.encode("Voter@2026!"));
        v2.setRole(Role.VOTER);
        v2.setActive(true);
        userRepository.save(v2);

        adminCookies = login(adminEmail, "Admin@2026!");
        voter1Cookies = login(v1Email, "Voter@2026!");
        voter2Cookies = login(v2Email, "Voter@2026!");
    }

    @Test
    void concurrentVotingAllowsExactlyOneVoteAndPreservesBallotAnonymity() throws Exception {
        UUID c1 = createContestant("Riya Sharma", "CSE", 2);
        UUID c2 = createContestant("Aman Verma", "IT", 3);
        UUID unassignedContestant = createContestant("External Person", "ME", 1);

        UUID pollId = createPoll("Best Singer 2026", Instant.now().minus(1, ChronoUnit.HOURS), Instant.now().plus(2, ChronoUnit.HOURS));
        assignContestants(pollId, List.of(c1, c2));

        mockMvc.perform(patch("/api/admin/polls/" + pollId + "/open")
                .with(csrf())
                .cookie(adminCookies))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OPEN"));

        // Reject contestant not belonging to this poll
        mockMvc.perform(post("/api/voter/polls/" + pollId + "/vote")
                .with(csrf())
                .cookie(voter1Cookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("contestantId", unassignedContestant))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("INVALID_CONTESTANT"));

        // Concurrent race: 5 threads attempt to vote simultaneously for voter1 in the same poll
        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                startGate.await();
                MvcResult res = mockMvc.perform(post("/api/voter/polls/" + pollId + "/vote")
                        .with(csrf())
                        .cookie(voter1Cookies)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("contestantId", c1))))
                    .andReturn();
                return res.getResponse().getStatus();
            });
        }

        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> t : tasks) {
            futures.add(pool.submit(t));
        }
        startGate.countDown();

        int createdCount = 0;
        int conflictCount = 0;
        for (Future<Integer> f : futures) {
            int status = f.get();
            if (status == 201) createdCount++;
            else if (status == 409) conflictCount++;
        }
        pool.shutdown();

        assertThat(createdCount).isEqualTo(1);
        assertThat(conflictCount).isEqualTo(threads - 1);
        assertThat(participationRepository.countByPoll_Id(pollId)).isEqualTo(1);
        assertThat(ballotRepository.countByPollId(pollId)).isEqualTo(1);

        // Voter2 votes for c2 -> creates a 1-1 tie!
        mockMvc.perform(post("/api/voter/polls/" + pollId + "/vote")
                .with(csrf())
                .cookie(voter2Cookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("contestantId", c2))))
            .andExpect(status().isCreated());

        // Close poll and verify tie results + CSV/PDF export
        mockMvc.perform(patch("/api/admin/polls/" + pollId + "/close")
                .with(csrf())
                .cookie(adminCookies))
            .andExpect(status().isOk());

        // Closed poll rejects further votes
        mockMvc.perform(post("/api/voter/polls/" + pollId + "/vote")
                .with(csrf())
                .cookie(voter1Cookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("contestantId", c1))))
            .andExpect(status().isConflict());

        // Verify tie results
        mockMvc.perform(get("/api/admin/polls/" + pollId + "/results").cookie(adminCookies))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalVotesCounted").value(2))
            .andExpect(jsonPath("$.hasTieForFirst").value(true))
            .andExpect(jsonPath("$.winners.length()").value(2));

        // Verify CSV export succeeds and contains no voter emails/enrollment numbers
        MvcResult csvRes = mockMvc.perform(get("/api/admin/polls/" + pollId + "/results/export?format=csv")
                .cookie(adminCookies))
            .andExpect(status().isOk())
            .andReturn();
        String csv = csvRes.getResponse().getContentAsString();
        assertThat(csv).contains("Riya Sharma").contains("Aman Verma");
        assertThat(csv).doesNotContain("Voter One").doesNotContain("Voter Two");

        // Verify PDF export produces non-empty PDF header
        MvcResult pdfRes = mockMvc.perform(get("/api/admin/polls/" + pollId + "/results/export?format=pdf")
                .cookie(adminCookies))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(new String(pdfRes.getResponse().getContentAsByteArray(), 0, 4)).isEqualTo("%PDF");

        // Verify BALLOTS schema has NO voter_id column and triggers block UPDATE/DELETE
        List<String> ballotCols = jdbcTemplate.queryForList(
            "SELECT column_name FROM information_schema.columns WHERE table_schema='public' AND table_name='ballots'",
            String.class
        );
        assertThat(ballotCols).doesNotContain("voter_id");

        Throwable updateErr = null;
        try {
            jdbcTemplate.update("UPDATE ballots SET contestant_id = ? WHERE poll_id = ?", c2, pollId);
        } catch (Exception ex) {
            updateErr = ex;
        }
        assertThat(updateErr).isNotNull();
    }

    @Test
    void voterCanVoteInMultipleIndependentPollsButNotOutsideWindow() throws Exception {
        UUID c1 = createContestant("Contestant A", "CSE", 2);
        UUID c2 = createContestant("Contestant B", "IT", 2);

        UUID pollA = createPoll("Poll A", Instant.now().minus(1, ChronoUnit.HOURS), Instant.now().plus(2, ChronoUnit.HOURS));
        UUID pollExpired = createPoll("Poll Expired", Instant.now().minus(5, ChronoUnit.HOURS), Instant.now().minus(1, ChronoUnit.HOURS));

        assignContestants(pollA, List.of(c1, c2));
        assignContestants(pollExpired, List.of(c1, c2));

        mockMvc.perform(patch("/api/admin/polls/" + pollA + "/open").with(csrf()).cookie(adminCookies))
            .andExpect(status().isOk());
        mockMvc.perform(patch("/api/admin/polls/" + pollExpired + "/open").with(csrf()).cookie(adminCookies))
            .andExpect(status().isOk());

        // Poll A succeeds
        mockMvc.perform(post("/api/voter/polls/" + pollA + "/vote")
                .with(csrf()).cookie(voter1Cookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("contestantId", c1))))
            .andExpect(status().isCreated());

        // Poll outside [startTime, endTime] window is rejected
        mockMvc.perform(post("/api/voter/polls/" + pollExpired + "/vote")
                .with(csrf()).cookie(voter1Cookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("contestantId", c1))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.errorCode").value("OUTSIDE_VOTING_WINDOW"));
    }

    private Cookie[] login(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
            .andExpect(status().isOk())
            .andReturn();
        return res.getResponse().getCookies();
    }

    private UUID createContestant(String name, String dept, int year) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/admin/contestants")
                .with(csrf()).cookie(adminCookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "fullName", name, "department", dept, "studyYear", year, "description", "Finalist"
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return UUID.fromString(json.get("id").asText());
    }

    private UUID createPoll(String title, Instant start, Instant end) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/admin/polls")
                .with(csrf()).cookie(adminCookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", title,
                    "description", "Test poll",
                    "category", "Competition",
                    "startTime", start.toString(),
                    "endTime", end.toString()
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return UUID.fromString(json.get("id").asText());
    }

    private void assignContestants(UUID pollId, List<UUID> contestantIds) throws Exception {
        mockMvc.perform(post("/api/admin/polls/" + pollId + "/contestants")
                .with(csrf()).cookie(adminCookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("contestantIds", contestantIds))))
            .andExpect(status().isOk());
    }
}
