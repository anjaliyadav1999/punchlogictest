package com.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import static org.junit.jupiter.api.Assertions.*;

public class PunchLogicTestTest {

    @Test
    void jsonOutput_hasFourDecimals_noSymbols_andExpectedFields() throws Exception {
        File tmp = File.createTempFile("punch-jsonc-", ".jsonc");
        tmp.deleteOnExit();
        String start = "2025-01-01 08:00:00";
        String end   = "2025-01-01 10:00:00";

        String jsonc = "{\n" +
                "  \"jobMeta\": [\n" +
                "    { \"job\": \"JobA\", \"rate\": 10.0, \"benefitsRate\": 1.5 }\n" +
                "  ],\n" +
                "  \"employeeData\": [\n" +
                "    { \"employee\": \"Ann\",\n" +
                "      \"timePunch\": [\n" +
                "        { \"job\": \"JobA\", \"start\": \"" + start + "\", \"end\": \"" + end + "\" }\n" +
                "      ]\n" +
                "    }\n" +
                "  ]\n" +
                "}\n";
        Files.writeString(tmp.toPath(), jsonc, StandardCharsets.UTF_8);

        // Capture stdout
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintStream oldOut = System.out;
        System.setOut(new PrintStream(baos, true, StandardCharsets.UTF_8));
        try {
            PunchLogicTest.main(new String[]{ tmp.getAbsolutePath() });
        } finally {
            System.out.flush();
            System.setOut(oldOut);
        }
        String out = baos.toString(StandardCharsets.UTF_8);
        ObjectMapper om = new ObjectMapper();
        JsonNode root = om.readTree(out);
        assertTrue(root.has("Ann"), "Output should have key 'Ann'");

        JsonNode ann = root.get("Ann");
        // Required fields
        assertTrue(ann.has("employee"));
        assertTrue(ann.has("regular"));
        assertTrue(ann.has("overtime"));
        assertTrue(ann.has("doubletime"));
        assertTrue(ann.has("wageTotal"));
        assertTrue(ann.has("benefitTotal"));

        String regular = ann.get("regular").asText();
        String overtime = ann.get("overtime").asText();
        String doubletime = ann.get("doubletime").asText();
        String wageTotal = ann.get("wageTotal").asText();
        String benefitTotal = ann.get("benefitTotal").asText();

        assertFalse(regular.contains("$") || regular.contains(","));
        assertFalse(wageTotal.contains("$") || wageTotal.contains(","));
        assertFalse(benefitTotal.contains("$") || benefitTotal.contains(","));
        assertTrue(regular.matches("\\d+\\.\\d{4}"), "regular should have 4 decimals");
        assertTrue(overtime.matches("\\d+\\.\\d{4}"), "overtime should have 4 decimals");
        assertTrue(doubletime.matches("\\d+\\.\\d{4}"), "doubletime should have 4 decimals");
        assertTrue(wageTotal.matches("\\d+\\.\\d{4}"), "wageTotal should have 4 decimals");
        assertTrue(benefitTotal.matches("\\d+\\.\\d{4}"), "benefitTotal should have 4 decimals");
        assertEquals("2.0000", regular);
        assertEquals("0.0000", overtime);
        assertEquals("0.0000", doubletime);
        assertEquals("20.0000", wageTotal);
        assertEquals("3.0000", benefitTotal);
    }
}
