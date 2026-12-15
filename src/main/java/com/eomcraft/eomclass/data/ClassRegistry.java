package com.eomcraft.eomclass.data;

import com.eomcraft.eomclass.EomClass;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * 서버 쪽 직업 목록. config/eomcraft_class/classes/*.json 을 읽는다.
 * 폴더가 없으면 README.md 와 예시 직업을 만든다.
 */
public final class ClassRegistry {
    private ClassRegistry() {
    }

    private static final String[] DEFAULT_FILES = {"README.md", "warrior.json", "archer.json", "paladin.json"};

    private static volatile Map<String, ClassDefinition> classes = Map.of();
    private static volatile List<String> lastProblems = List.of();

    public static Path dir() {
        return FMLPaths.CONFIGDIR.get().resolve(EomClass.MOD_ID).resolve("classes");
    }

    public static synchronized void load() {
        Path dir = dir();
        List<String> problems = new ArrayList<>();
        try {
            if (!Files.isDirectory(dir)) {
                Files.createDirectories(dir);
                for (String name : DEFAULT_FILES) {
                    copyDefault(name, dir.resolve(name));
                }
            } else if (!Files.exists(dir.resolve("README.md"))) {
                copyDefault("README.md", dir.resolve("README.md"));
            }
        } catch (IOException e) {
            EomClass.LOGGER.error("Could not create {}", dir, e);
        }

        Map<String, ClassDefinition> loaded = new LinkedHashMap<>();
        if (Files.isDirectory(dir)) {
            List<Path> files;
            try (Stream<Path> s = Files.list(dir)) {
                files = s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".json")).sorted().toList();
            } catch (IOException e) {
                EomClass.LOGGER.error("Could not list {}", dir, e);
                files = List.of();
            }
            for (Path file : files) {
                String fileName = file.getFileName().toString();
                String id = fileName.substring(0, fileName.length() - 5).toLowerCase();
                if (!id.matches("[a-z0-9_.\\-]+")) {
                    problems.add(fileName + ": file name must be lowercase a-z 0-9 _ - .");
                    continue;
                }
                try {
                    JsonElement el = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                    if (!el.isJsonObject()) {
                        problems.add(fileName + ": not a JSON object");
                        continue;
                    }
                    ClassDefinition def = ClassDefinition.parse(id, el.getAsJsonObject());
                    def.validateItems();
                    for (String p : def.problems) {
                        problems.add(fileName + ": " + p);
                    }
                    if (def.enabled) {
                        loaded.put(id, def);
                    }
                } catch (Exception e) {
                    problems.add(fileName + ": " + e.getMessage());
                }
            }
        }

        List<ClassDefinition> sorted = new ArrayList<>(loaded.values());
        sorted.sort(ORDER);
        Map<String, ClassDefinition> result = new LinkedHashMap<>();
        for (ClassDefinition d : sorted) {
            result.put(d.id, d);
        }
        classes = result;
        lastProblems = List.copyOf(problems);
        for (String p : problems) {
            EomClass.LOGGER.warn("[eomcraft_class] {}", p);
        }
        EomClass.LOGGER.info("[eomcraft_class] Loaded {} classes from {}", result.size(), dir);
    }

    public static final Comparator<ClassDefinition> ORDER =
            Comparator.<ClassDefinition>comparingInt(d -> d.order).thenComparing(d -> d.id);

    private static void copyDefault(String name, Path target) throws IOException {
        try (InputStream in = ClassRegistry.class.getResourceAsStream("/defaults/classes/" + name)) {
            if (in != null) {
                Files.copy(in, target);
            }
        }
    }

    @Nullable
    public static ClassDefinition get(String id) {
        return id == null ? null : classes.get(id);
    }

    public static Collection<ClassDefinition> all() {
        return classes.values();
    }

    /** 메뉴에 보이는 직업 (hidden 제외). */
    public static List<ClassDefinition> selectable() {
        return classes.values().stream().filter(d -> !d.hidden).toList();
    }

    public static List<String> problems() {
        return lastProblems;
    }

    /** 클라이언트 동기화용 (id → 원본 JSON). */
    public static Map<String, String> snapshot() {
        Map<String, String> out = new LinkedHashMap<>();
        for (ClassDefinition d : classes.values()) {
            JsonObject o = JsonParser.parseString(d.json).getAsJsonObject();
            o.remove("commands"); // 서버에서만 쓰는 값
            out.put(d.id, o.toString());
        }
        return out;
    }
}
