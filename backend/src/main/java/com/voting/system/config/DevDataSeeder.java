package com.voting.system.config;

import com.voting.system.entity.ContestantEntity;
import com.voting.system.entity.PollContestantEntity;
import com.voting.system.entity.PollEntity;
import com.voting.system.entity.PollStatus;
import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import com.voting.system.repository.ContestantRepository;
import com.voting.system.repository.PollContestantRepository;
import com.voting.system.repository.PollRepository;
import com.voting.system.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds initial development accounts and sample competitions ONLY when running in 'dev' profile
 * and the database has no users yet. Never runs in 'prod' or 'test'.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final UserRepository userRepository;
    private final PollRepository pollRepository;
    private final ContestantRepository contestantRepository;
    private final PollContestantRepository pollContestantRepository;
    private final PasswordEncoder passwordEncoder;

    public DevDataSeeder(
        UserRepository userRepository,
        PollRepository pollRepository,
        ContestantRepository contestantRepository,
        PollContestantRepository pollContestantRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.pollRepository = pollRepository;
        this.contestantRepository = contestantRepository;
        this.pollContestantRepository = pollContestantRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        UserEntity admin = new UserEntity();
        admin.setFullName("Prof. Kavita Namdev (Admin)");
        admin.setEmail("admin@acropolis.edu.in");
        admin.setPasswordHash(passwordEncoder.encode("Admin@2026!"));
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        admin.setEmailVerified(true);
        admin = userRepository.save(admin);

        UserEntity voter1 = new UserEntity();
        voter1.setFullName("Karan Mehta");
        voter1.setEmail("karan.mehta@acropolis.edu.in");
        voter1.setEnrollmentNumber("0827CS241001");
        voter1.setPasswordHash(passwordEncoder.encode("Voter@2026!"));
        voter1.setRole(Role.VOTER);
        voter1.setActive(true);
        voter1.setEmailVerified(true);
        userRepository.save(voter1);

        UserEntity voter2 = new UserEntity();
        voter2.setFullName("Sana Khan");
        voter2.setEmail("sana.khan@acropolis.edu.in");
        voter2.setEnrollmentNumber("0827CS241002");
        voter2.setPasswordHash(passwordEncoder.encode("Voter@2026!"));
        voter2.setRole(Role.VOTER);
        voter2.setActive(true);
        voter2.setEmailVerified(true);
        userRepository.save(voter2);

        ContestantEntity c1 = createContestant("Riya Sharma", "CSE", 2, "Classical & contemporary vocalist.");
        ContestantEntity c2 = createContestant("Aman Verma", "IT", 3, "Acoustic singer-songwriter and music club lead.");
        ContestantEntity c3 = createContestant("Neha Patel", "ECE", 2, "Freestyle dancer and stage performer.");
        ContestantEntity c4 = createContestant("Aarav Joshi", "CSE", 1, "Mr. Fresher finalist and robotics enthusiast.");
        ContestantEntity c5 = createContestant("Devansh Kulkarni", "ME", 1, "Mr. Fresher finalist and state badminton player.");

        Instant now = Instant.now();
        PollEntity openPoll = new PollEntity();
        openPoll.setTitle("Best Singer Competition 2026");
        openPoll.setDescription("Annual Acropolis campus vocal selection competition.");
        openPoll.setCategory("Cultural - Music");
        openPoll.setStartTime(now.minus(1, ChronoUnit.DAYS));
        openPoll.setEndTime(now.plus(7, ChronoUnit.DAYS));
        openPoll.setStatus(PollStatus.OPEN);
        openPoll.setCreatedBy(admin);
        openPoll = pollRepository.save(openPoll);

        for (ContestantEntity c : List.of(c1, c2, c3)) {
            PollContestantEntity pc = new PollContestantEntity();
            pc.setPoll(openPoll);
            pc.setContestant(c);
            pollContestantRepository.save(pc);
        }

        PollEntity scheduledPoll = new PollEntity();
        scheduledPoll.setTitle("Mr. Fresher 2026");
        scheduledPoll.setDescription("Select Mr. Fresher 2026 from first-year finalists.");
        scheduledPoll.setCategory("Fresher Selection");
        scheduledPoll.setStartTime(now.plus(2, ChronoUnit.DAYS));
        scheduledPoll.setEndTime(now.plus(10, ChronoUnit.DAYS));
        scheduledPoll.setStatus(PollStatus.SCHEDULED);
        scheduledPoll.setCreatedBy(admin);
        scheduledPoll = pollRepository.save(scheduledPoll);

        for (ContestantEntity c : List.of(c4, c5)) {
            PollContestantEntity pc = new PollContestantEntity();
            pc.setPoll(scheduledPoll);
            pc.setContestant(c);
            pollContestantRepository.save(pc);
        }

        log.info("Seeded development data (Admin: admin@acropolis.edu.in, Voters: karan.mehta@acropolis.edu.in / sana.khan@acropolis.edu.in).");
    }

    private ContestantEntity createContestant(String name, String dept, int year, String desc) {
        ContestantEntity c = new ContestantEntity();
        c.setFullName(name);
        c.setDepartment(dept);
        c.setStudyYear(year);
        c.setDescription(desc);
        return contestantRepository.save(c);
    }
}
