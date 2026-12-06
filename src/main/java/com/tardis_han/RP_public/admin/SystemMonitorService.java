package com.tardis_han.RP_public.admin;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class SystemMonitorService {

    private static final Path THERMAL_PATH = Path.of("/sys/class/thermal/thermal_zone0/temp");
    private static final Path MEMINFO_PATH = Path.of("/proc/meminfo");
    private static final Path UPTIME_PATH = Path.of("/proc/uptime");

    public String getSystemReport() {
        String tempText = readTemperatureCelsius()
                .map(t -> String.format(Locale.US, "%.1f °C", t))
                .orElse("n/a (не Linux/нет thermal_zone0)");

        String ramText = readMemorySummary().orElse("n/a");
        String uptimeText = readUptimeSummary().orElse("n/a");
        String serviceStatus = readServiceStatus("tg-bot.service");

        return """
                🖥️ *tardis (Raspberry Pi)*
                • Температура SoC: *%s*
                • Память (RAM): *%s*
                • Аптайм: *%s*
                • `tg-bot.service`: *%s*
                """.formatted(tempText, ramText, uptimeText, serviceStatus);
    }

    public java.util.Optional<Double> readTemperatureCelsius() {
        try {
            if (!Files.isReadable(THERMAL_PATH)) {
                return java.util.Optional.empty();
            }
            String raw = Files.readString(THERMAL_PATH, StandardCharsets.UTF_8).trim();
            double milliCelsius = Double.parseDouble(raw);
            return java.util.Optional.of(milliCelsius / 1000.0);
        } catch (Exception e) {
            return java.util.Optional.empty();
        }
    }

    private java.util.Optional<String> readMemorySummary() {
        try {
            if (!Files.isReadable(MEMINFO_PATH)) {
                return java.util.Optional.empty();
            }
            long totalKb = -1;
            long availKb = -1;
            for (String line : Files.readAllLines(MEMINFO_PATH, StandardCharsets.UTF_8)) {
                if (line.startsWith("MemTotal:")) {
                    totalKb = parseKb(line);
                } else if (line.startsWith("MemAvailable:")) {
                    availKb = parseKb(line);
                }
            }
            if (totalKb <= 0 || availKb < 0) {
                return java.util.Optional.empty();
            }
            long usedMb = (totalKb - availKb) / 1024;
            long totalMb = totalKb / 1024;
            return java.util.Optional.of(usedMb + " / " + totalMb + " MB свободно-учётный");
        } catch (Exception e) {
            return java.util.Optional.empty();
        }
    }

    private long parseKb(String memInfoLine) {
        String digits = memInfoLine.replaceAll("\\D+", "");
        return digits.isEmpty() ? -1L : Long.parseLong(digits);
    }

    private java.util.Optional<String> readUptimeSummary() {
        try {
            if (!Files.isReadable(UPTIME_PATH)) {
                return java.util.Optional.empty();
            }
            String firstToken = Files.readString(UPTIME_PATH, StandardCharsets.UTF_8).trim().split("\\s+")[0];
            long seconds = (long) Double.parseDouble(firstToken);
            Duration d = Duration.ofSeconds(seconds);
            long days = d.toDays();
            long hours = d.toHoursPart();
            long minutes = d.toMinutesPart();
            return java.util.Optional.of(days + "d " + hours + "h " + minutes + "m");
        } catch (Exception e) {
            return java.util.Optional.empty();
        }
    }

    public String readServiceStatus(String unitName) {
        try {
            ProcessBuilder pb = new ProcessBuilder("systemctl", "is-active", unitName);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                output = reader.lines().collect(Collectors.joining(" ")).trim();
            }
            int code = process.waitFor();
            if (output.isEmpty()) {
                return code == 0 ? "active" : "exit(" + code + ")";
            }
            return output;
        } catch (Exception e) {
            return "unavailable";
        }
    }
}