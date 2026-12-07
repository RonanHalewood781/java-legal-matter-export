package com.example.legalexport;

import java.time.LocalDate;

public final class ExportExample {
    public static void main(String[] args) throws Exception {
        LayeredConfig config = LayeredConfig.fromEnvironment();
        InfraiClient client = new InfraiClient(config);
        client.createBucket();
        MatterExportService service = new MatterExportService(client, config);
        MatterExportService.MatterIntake matter = new MatterExportService.MatterIntake(
                "MAT-1042", "Northstar Finance", "settlement-signed.pdf", LocalDate.of(2026, 10, 20), LocalDate.of(2026, 10, 27));
        MatterExportService.ExportReceipt receipt = service.export(matter, LocalDate.of(2026, 10, 23));
        System.out.println("follow_up=" + receipt.followUpDecision());
        System.out.println("download_url=" + receipt.downloadUrl());
    }
}
