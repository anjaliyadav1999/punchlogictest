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
        public String start;
        public String end;
    }
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final BigDecimal SECONDS_PER_HOUR = new BigDecimal("3600");
    private static final int INTERNAL_SCALE = 12; // high internal precision
    private static final int OUT_SCALE = 4;       // required output precision

    private static BigDecimal bd(double d) { return new BigDecimal(Double.toString(d)); }
    static long[] allocateSeconds(long punchSecs, long cumulativeBeforeSecs) {
        if (punchSecs <= 0) return new long[]{0,0,0};
        long remaining = punchSecs;

        long regCap = Math.max(0L, 40L * 3600L - cumulativeBeforeSecs);
        long reg = Math.min(regCap, remaining);
        remaining -= reg;

        long afterReg = Math.max(cumulativeBeforeSecs, 40L * 3600L);
        long otCap = Math.max(0L, 48L * 3600L - afterReg);
        long ot = Math.min(otCap, remaining);
        remaining -= ot;

        long dt = Math.max(0L, remaining);
        return new long[]{reg, ot, dt};
    }
    static double[] allocate(double punchHours, double cumulativeBefore) {
        long punchSecs = Math.round(punchHours * 3600.0);
        long cumulativeSecs = Math.round(cumulativeBefore * 3600.0);
        long[] s = allocateSeconds(punchSecs, cumulativeSecs);
        return new double[]{ s[0] / 3600.0, s[1] / 3600.0, s[2] / 3600.0 };
    }

    public static void main(String[] args) throws Exception {
        String inputPath = (args.length > 0) ? args[0] : "PunchLogicTest.jsonc";

        ObjectMapper om = new ObjectMapper()
                .configure(SerializationFeature.INDENT_OUTPUT, true)     // pretty JSON
                .configure(JsonParser.Feature.ALLOW_COMMENTS, true)       // JSONC
                .configure(SerializationFeature.WRITE_BIGDECIMAL_AS_PLAIN, true);

        Root root = om.readValue(Paths.get(inputPath).toFile(), Root.class);

        Map<String, JobMeta> jobMap = new HashMap<>();
        for (JobMeta jm : root.jobMeta) jobMap.put(jm.job, jm);
        Map<String, Map<String, String>> out = new LinkedHashMap<>();

        for (EmployeeData emp : root.employeeData) {
            List<TimePunch> punches = new ArrayList<>(emp.timePunch);
            punches.sort(Comparator.comparing(p -> LocalDateTime.parse(p.start, TS)));

            long cumulativeSecs = 0L;

            BigDecimal regH = BigDecimal.ZERO;
            BigDecimal otH  = BigDecimal.ZERO;
            BigDecimal dtH  = BigDecimal.ZERO;

            BigDecimal wage = BigDecimal.ZERO;
            BigDecimal benefits = BigDecimal.ZERO;

            for (TimePunch p : punches) {
                JobMeta jm = jobMap.get(p.job);
                if (jm == null) continue; // unknown job -> skip

                LocalDateTime s = LocalDateTime.parse(p.start, TS);
                LocalDateTime e = LocalDateTime.parse(p.end, TS);
                long secs = Duration.between(s, e).getSeconds();
                if (secs <= 0) continue;

                long[] parts = allocateSeconds(secs, cumulativeSecs);
                long rS = parts[0], oS = parts[1], dS = parts[2];

                BigDecimal rH = new BigDecimal(rS).divide(SECONDS_PER_HOUR, INTERNAL_SCALE, RoundingMode.HALF_UP);
                BigDecimal oH = new BigDecimal(oS).divide(SECONDS_PER_HOUR, INTERNAL_SCALE, RoundingMode.HALF_UP);
                BigDecimal dH = new BigDecimal(dS).divide(SECONDS_PER_HOUR, INTERNAL_SCALE, RoundingMode.HALF_UP);

                regH = regH.add(rH);
                otH  = otH.add(oH);
                dtH  = dtH.add(dH);

                BigDecimal rate = bd(jm.rate);
                BigDecimal ben  = bd(jm.benefitsRate);

                wage = wage.add(rH.multiply(rate));
                wage = wage.add(oH.multiply(rate).multiply(new BigDecimal("1.5")));
                wage = wage.add(dH.multiply(rate).multiply(new BigDecimal("2.0")));

                benefits = benefits.add(rH.add(oH).add(dH).multiply(ben));

                cumulativeSecs += rS + oS + dS;
            }

            // Round ONCE at the end to 4 decimals (no symbols)
            Map<String, String> rec = new LinkedHashMap<>();
            rec.put("employee",   emp.employee);
            rec.put("regular",    regH.setScale(OUT_SCALE, RoundingMode.HALF_UP).toPlainString());
            rec.put("overtime",   otH .setScale(OUT_SCALE, RoundingMode.HALF_UP).toPlainString());
            rec.put("doubletime", dtH .setScale(OUT_SCALE, RoundingMode.HALF_UP).toPlainString());
            rec.put("wageTotal",  wage.setScale(OUT_SCALE, RoundingMode.HALF_UP).toPlainString());
            rec.put("benefitTotal", benefits.setScale(OUT_SCALE, RoundingMode.HALF_UP).toPlainString());

            out.put(emp.employee, rec);
        }

        // Print JSON to stdout
        System.out.println(om.writeValueAsString(out));
    }
}
