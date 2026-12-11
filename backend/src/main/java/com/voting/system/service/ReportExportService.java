package com.voting.system.service;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.voting.system.dto.results.ResultDtos.ContestantRankingItem;
import com.voting.system.dto.results.ResultDtos.PollResultsResponse;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.springframework.stereotype.Service;

/**
 * Exports aggregate poll results in CSV or PDF without exposing any voter identities or ballot timestamps.
 */
@Service
public class ReportExportService {

    public byte[] exportCsv(PollResultsResponse results) {
        StringBuilder sb = new StringBuilder();
        sb.append("Poll Title,Category,Status,Total Eligible Voters,Total Turnout,Turnout %,Total Ballots\n");
        sb.append(csvCell(results.title())).append(',')
          .append(csvCell(results.category())).append(',')
          .append(csvCell(results.status().name())).append(',')
          .append(results.totalEligibleVoters()).append(',')
          .append(results.totalTurnout()).append(',')
          .append(results.turnoutPercentage()).append(',')
          .append(results.totalVotesCounted()).append('\n');

        sb.append('\n');
        sb.append("Rank,Contestant Name,Department,Study Year,Total Votes,Vote Share %,Tie\n");
        for (ContestantRankingItem item : results.rankings()) {
            sb.append(item.rank()).append(',')
              .append(csvCell(item.fullName())).append(',')
              .append(csvCell(item.department())).append(',')
              .append(item.studyYear()).append(',')
              .append(item.voteCount()).append(',')
              .append(item.votePercentage()).append(',')
              .append(item.tie() ? "YES" : "NO").append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportPdf(PollResultsResponse results) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 42, 36);
        try {
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(15, 44, 89));
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

            document.add(new Paragraph("Official Poll Results Report", titleFont));
            document.add(new Paragraph("Poll: " + results.title() + " (" + results.category() + ")", subtitleFont));
            document.add(new Paragraph("Status: " + results.status() + " | Generated: " + Instant.now(), subtitleFont));
            document.add(new Paragraph(String.format(
                "Turnout: %d / %d active voters (%.2f%%) | Total Anonymous Ballots Counted: %d",
                results.totalTurnout(),
                results.totalEligibleVoters(),
                results.turnoutPercentage(),
                results.totalVotesCounted()
            ), subtitleFont));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[]{1.2f, 3.0f, 2.0f, 1.2f, 1.5f, 1.5f, 1.2f});
            table.setWidthPercentage(100);

            String[] headers = {"Rank", "Contestant", "Department", "Year", "Votes", "Share %", "Tie"};
            for (String header : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(header, headerFont));
                cell.setBackgroundColor(new Color(28, 78, 128));
                cell.setPadding(6);
                table.addCell(cell);
            }

            for (ContestantRankingItem item : results.rankings()) {
                table.addCell(new Phrase(String.valueOf(item.rank()), cellFont));
                table.addCell(new Phrase(item.fullName(), cellFont));
                table.addCell(new Phrase(item.department(), cellFont));
                table.addCell(new Phrase(String.valueOf(item.studyYear()), cellFont));
                table.addCell(new Phrase(String.valueOf(item.voteCount()), cellFont));
                table.addCell(new Phrase(item.votePercentage() + "%", cellFont));
                table.addCell(new Phrase(item.tie() ? "Yes" : "No", cellFont));
            }

            document.add(table);
            document.add(new Paragraph(" "));
            document.add(new Paragraph(
                "Privacy Notice: Results are aggregated exclusively from anonymous BALLOTS records. "
                    + "Individual voter selections are never exposed in administrative reports.",
                subtitleFont
            ));
        } finally {
            document.close();
        }
        return out.toByteArray();
    }

    /**
     * Prevents CSV formula injection (=, +, -, @, tab, CR) and escapes quotes per RFC 4180.
     */
    private static String csvCell(String raw) {
        if (raw == null) {
            return "\"\"";
        }
        String sanitized = raw;
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                sanitized = "'" + sanitized;
            }
        }
        return "\"" + sanitized.replace("\"", "\"\"") + "\"";
    }
}
