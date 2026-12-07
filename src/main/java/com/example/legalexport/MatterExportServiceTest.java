package com.example.legalexport;

import java.time.LocalDate;

public final class MatterExportServiceTest {
    public static void main(String[] args) {
        String decision = MatterExportService.deadlineDecision(LocalDate.of(2026, 10, 27), LocalDate.of(2026, 10, 23));
        if (!"FOLLOW_UP_REQUIRED".equals(decision)) throw new AssertionError(decision);
        System.out.println("PASS deadline decision: " + decision);
    }
}
