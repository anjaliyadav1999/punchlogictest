package com.example;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Reads PunchLogicTest.jsonc and prints per-employee totals:
 * Regular Hours (≤40), Overtime (40–48), Doubletime (>48), Wage Total, Benefits Total.
 * - OT multiplier = 1.5x wages
 * - DT multiplier = 2.0x wages
 * - Benefits paid flat per hour (no multipliers)
 *
 * Run:
 *   mvn exec:java                     # defaults to ./PunchLogicTest.jsonc
 *   mvn exec:java -Dexec.args="path/to/PunchLogicTest.jsonc"
 */
public class PunchLogicTest {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Root {
        public List<JobMeta> jobMeta;
        public List<EmployeeData> employeeData;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class JobMeta {
        public String job;
        public double rate;
        public double benefitsRate;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EmployeeData {
        public String employee;
        public List<TimePunch> timePunch;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TimePunch {
        public String job;
        public String start; // "yyyy-MM-dd HH:mm:ss"
        public String end;   // "yyyy-MM-dd HH:mm:ss"
    }
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static BigDecimal money(double d) {
        return new BigDecimal(Double.toString(d)).setScale(2, RoundingMode.HALF_UP);
    }
    static double[] allocate(double punchHours, double cumulativeBefore) {
        double remaining = punchHours;

        double regCap = Math.max(0.0, 40.0 - cumulativeBefore);
        double reg = Math.max(0.0, Math.min(regCap, remaining));
        remaining -= reg;

        double otBase = Math.max(cumulativeBefore, 40.0);
        double otCap = Math.max(0.0, 48.0 - otBase);
        double ot = Math.max(0.0, Math.min(otCap, remaining));
        remaining -= ot;

        double dt = Math.max(0.0, remaining);
        return new double[]{reg, ot, dt};
    }
    public static void main(String[] args) throws Exception {
        // If no arg given, default to ./PunchLogicTest.jsonc in project root
        String inputPath = (args.length > 0) ? args[0] : "PunchLogicTest.jsonc";

        ObjectMapper om = new ObjectMapper()
                .configure(SerializationFeature.INDENT_OUTPUT, true)
                .configure(JsonParser.Feature.ALLOW_COMMENTS, true); 

        Root root = om.readValue(Paths.get(inputPath).toFile(), Root.class);

        Map<String, JobMeta> jobMeta = new HashMap<>();
        for (JobMeta jm : root.jobMeta) jobMeta.put(jm.job, jm);

        System.out.println("Employee,Regular Hours,Overtime Hours,Doubletime Hours,Wage Total,Benefits Total");
        for (EmployeeData emp : root.employeeData) {
            List<TimePunch> punches = new ArrayList<>(emp.timePunch);
            punches.sort(Comparator.comparing(p -> LocalDateTime.parse(p.start, TS)));

            double cumulative = 0.0;
            double reg = 0.0, ot = 0.0, dt = 0.0;
            BigDecimal wage = money(0), benefits = money(0);

            for (TimePunch p : punches) {
                JobMeta jm = jobMeta.get(p.job);
                if (jm == null) continue;

                LocalDateTime s = LocalDateTime.parse(p.start, TS);
                LocalDateTime e = LocalDateTime.parse(p.end, TS);
                long secs = Duration.between(s, e).getSeconds();
                if (secs <= 0) continue;

                double hours = secs / 3600.0;

                double[] parts = allocate(hours, cumulative);
                double r = parts[0], o = parts[1], d = parts[2];

                BigDecimal w = money(r * jm.rate + o * jm.rate * 1.5 + d * jm.rate * 2.0);
                BigDecimal b = money((r + o + d) * jm.benefitsRate);

                reg += r; ot += o; dt += d;
                wage = wage.add(w);
                benefits = benefits.add(b);
                cumulative += (r + o + d);
            }
            reg = Math.round(reg * 100.0) / 100.0;
            ot  = Math.round(ot  * 100.0) / 100.0;
            dt  = Math.round(dt  * 100.0) / 100.0;

            System.out.printf(Locale.US, "%s,%.2f,%.2f,%.2f,$%.2f,$%.2f%n",
                    emp.employee, reg, ot, dt, wage.doubleValue(), benefits.doubleValue());
        }
    }
}
