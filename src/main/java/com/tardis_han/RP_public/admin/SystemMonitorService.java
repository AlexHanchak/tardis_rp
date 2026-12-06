package com.tardis_han.RP_public.admin;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class SystemMonitorService {

    private static final Path THERMAL_PATH = Path.of("/sys/class/thermal/thermal_zone0/temp");
    private static final Path MEMINFO_PATH = Path.of("/proc/meminfo");
    private static final Path UPTIME_PATH = Path.of("/proc/uptime");
    private static final Path LOADAVG_PATH = Path.of("/proc/loadavg");
    private static final Path ROOT_PATH = Path.of("/");

    private static final double TEMP_WARN_CELSIUS = 75.0;
    private static final double TEMP_CRIT_CELSIUS = 80.0;

    public String getSystemReport() {
        String tempText = formatTemperatureLine();
        String ramText = readMemorySummary().orElse("n/a");
        String loadText = readLoadAverage().orElse("n/a");
        String diskText = readDiskSummary().orElse("n/a");
        String uptimeText = readUptimeSummary().orElse("n/a");
        String serviceStatus = readServiceStatus("tg-bot.service");

        return """
                tardis (Raspberry Pi)
                • Температура SoC: %s
                • Нагрузка (load avg): %s
                • Память (RAM): %s
                • Диск (/): %s
                • Аптайм: %s
                • tg-bot.service: %s
                """.formatted(tempText, loadText, ramText, diskText, uptimeText, serviceStatus).trim();
    }

    private String formatTemperatureLine() {
        Optional<Double> tempOpt = readTemperatureCelsius();
        if (tempOpt.isEmpty()) {
            return "n/a";
        }
        double temp = tempOpt.get();
        String formatted = String.format(Locale.US, "%.1f °C", temp);
        if (temp >= TEMP_CRIT_CELSIUS) {
            return formatted + " [КРИТИЧНО]";
        }
        if (temp >= TEMP_WARN_CELSIUS) {
            return formatted + " [ВЫСОКАЯ]";
        }
        return formatted;
    }

    public Optional<Double> readTemperatureCelsius() {
        try {
            if (!Files.isReadable(THERMAL_PATH)) {
                return Optional.empty();
            }
            String raw = Files.readString(THERMAL_PATH, StandardCharsets.UTF_8).trim();
            return Optional.of(Double.parseDouble(raw) / 1000.0);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private Optional<String> readLoadAverage() {
        try {
            if (!Files.isReadable(LOADAVG_PATH)) {
                return Optional.empty();
            }
            String[] parts = Files.readString(LOADAVG_PATH, StandardCharsets.UTF_8).trim().split("\\s+");
            if (parts.length < 3) {
                return Optional.empty();
            }
            return Optional.of(parts[0] + " / " + parts[1] + " / " + parts[2]);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private Optional<String> readMemorySummary() {
        try {
            if (!Files.isReadable(MEMINFO_PATH)) {
                return Optional.empty();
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
                return Optional.empty();
            }
            long usedMb = (totalKb - availKb) / 1024;
            long totalMb = totalKb / 1024;
            return Optional.of(usedMb + " / " + totalMb + " MB занято");
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private Optional<String> readDiskSummary() {
        try {
            FileStore store = Files.getFileStore(ROOT_PATH);
            long totalGb = store.getTotalSpace() / (1024L * 1024L * 1024L);
            long availGb = store.getUsableSpace() / (1024L * 1024L * 1024L);
            long usedGb = Math.max(0L, totalGb - availGb);
            return Optional.of(usedGb + " / " + totalGb + " GB занято (" + availGb + " GB свободно)");
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private long parseKb(String memInfoLine) {
        String digits = memInfoLine.replaceAll("\\D+", "");
        return digits.isEmpty() ? -1L : Long.parseLong(digits);
    }

    private Optional<String> readUptimeSummary() {
        try {
            if (!Files.isReadable(UPTIME_PATH)) {
                return Optional.empty();
            }
            String firstToken = Files.readString(UPTIME_PATH, StandardCharsets.UTF_8).trim().split("\\s+")[0];
            Duration d = Duration.ofSeconds((long) Double.parseDouble(firstToken));
            return Optional.of(d.toDays() + "d " + d.toHoursPart() + "h " + d.toMinutesPart() + "m");
        } catch (Exception e) {
            return Optional.empty();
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
            return output.isEmpty() ? (code == 0 ? "active" : "exit(" + code + ")") : output;
        } catch (Exception e) {
            return "unavailable";
        }
    }
}