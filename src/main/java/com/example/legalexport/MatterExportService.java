package com.example.legalexport;

import java.io.IOException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class MatterExportService {
    public record MatterIntake(String matterId, String clientName, String signedDocumentName, LocalDate signedOn, LocalDate deadline) {}
    public record ExportReceipt(String csv, String downloadUrl, String followUpDecision) {}

    private final InfraiClient infraiClient;
    private final LayeredConfig config;

    public MatterExportService(InfraiClient infraiClient, LayeredConfig config) {
        this.infraiClient = infraiClient;
        this.config = config;
    }

    public ExportReceipt export(MatterIntake matter, LocalDate today) throws IOException, InterruptedException {
        String decision = deadlineDecision(matter.deadline(), today);
        String csv = "matter_id,client_name,signed_document,signed_on,deadline,follow_up\n" +
                csv(matter.matterId()) + "," + csv(matter.clientName()) + "," + csv(matter.signedDocumentName()) + "," +
                matter.signedOn() + "," + matter.deadline() + "," + decision + "\n";
        String key = "matters/" + matter.matterId() + ".csv";
        infraiClient.putObject(key, csv, "export-" + matter.matterId());
        String url = infraiClient.presignGet(key);
        infraiClient.generatePdf(csv, "pdf-" + matter.matterId());
        return new ExportReceipt(csv, url, decision);
    }

    public static String deadlineDecision(LocalDate deadline, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, deadline);
        return days <= 7 ? "FOLLOW_UP_REQUIRED" : "MONITOR";
    }

    private static String csv(String value) { return "\"" + value.replace("\"", "\"\"") + "\""; }
}
