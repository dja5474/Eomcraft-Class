package com.eomcraft.eomclass.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 직업 하나. config/eomcraft_class/classes/&lt;id&gt;.json 한 파일과 1:1.
 * 서버가 원본 JSON 을 클라이언트로 보내고, 클라이언트도 같은 코드로 해석한다.
 */
public final class ClassDefinition {
    public final String id;
    public final String json;
    public final Component name;
    public final Component description;
    @Nullable
    public final String icon;
    public final int order;
    public final List<StatLine> stats;
    public final List<AttributeEntry> attributes;
    public final String mainHand;
    public final String offHand;
    /** head, chestplate, leggings, boots 순서. 실제 칸은 아이템 종류로 정해진다. */
    public final List<String> armor;
    public final List<SlotEntry> slots;
    public final List<String> items;
    public final List<String> commands;
    public final List<SkillInfo> skills;
    public final boolean hidden;
    public final boolean enabled;
    /** 해석 중 발견한 문제 (로그·OP 알림용). */
    public final List<String> problems = new ArrayList<>();

    public record AttributeEntry(ResourceLocation attribute, double value, AttributeModifier.Operation operation, String raw) {
        public UUID uuid(String classId, int index) {
            return UUID.nameUUIDFromBytes(("eomcraft_class:" + classId + ":" + index + ":" + attribute).getBytes());
        }

        @Nullable
        public Attribute resolve() {
            return ForgeRegistries.ATTRIBUTES.getValue(attribute);
        }
    }

    /** Curios 슬롯 시작 장비. {@code 슬롯이름=아이템}. */
    public record SlotEntry(String slot, String item) {
        public ItemStack stack() {
            return ItemSpec.parse(item);
        }
    }

    /** good: true=초록, false=빨강, null=기본색. value 가 비어 있으면 label 한 줄만 그린다. */
    public record StatLine(Component label, Component value, @Nullable Boolean good) {
    }

    public record SkillInfo(@Nullable String id, Component name, Component description, @Nullable String icon,
                            int cooldownTicks, int stacks, boolean passive, boolean drawback,
                            Map<String, Double> values) {
    }

    /** 이 직업이 가진, 모드 코드로 작동하는 패시브. */
    private final Map<Passive, ActivePassive> passives = new EnumMap<>(Passive.class);

    @Nullable
    public ActivePassive passive(Passive type) {
        return passives.get(type);
    }

    private static final String[] ARMOR_KEYS = {"head", "helmet", "chestplate", "leggings", "boots"};
    private static final String[] OLD_KEYS = {"armor", "skills", "passives"};

    private ClassDefinition(String id, JsonObject o) {
        this.id = id;
        this.json = o.toString();
        this.name = o.has("name") ? TextUtil.text(o.get("name")) : Component.literal(id);
        this.description = TextUtil.text(o.get("description"));
        this.icon = str(o, "icon", null);
        this.order = o.has("order") ? safeInt(o.get("order")) : 0;
        this.mainHand = str(o, "main_hand", "");
        this.offHand = str(o, "off_hand", "");
        this.armor = new ArrayList<>();
        for (String key : ARMOR_KEYS) {
            armor.addAll(strings(o, key));
        }
        this.slots = new ArrayList<>();
        for (String raw : strings(o, "slot")) {
            int eq = raw.indexOf('=');
            if (eq <= 0 || raw.substring(eq + 1).isBlank()) {
                problems.add("bad slot '" + raw + "' (expected slot_name=namespace:item)");
            } else {
                slots.add(new SlotEntry(raw.substring(0, eq).trim(), raw.substring(eq + 1).trim()));
            }
        }
        for (String old : OLD_KEYS) {
            if (o.has(old)) {
                problems.add("'" + old + "' is no longer used, see README.md");
            }
        }
        this.items = strings(o, "items");
        this.commands = strings(o, "commands");
        this.hidden = bool(o, "hidden", false);
        this.enabled = bool(o, "enabled", true);

        this.attributes = new ArrayList<>();
        for (String raw : strings(o, "attributes")) {
            AttributeEntry e = parseAttribute(raw);
            if (e != null) {
                attributes.add(e);
            }
        }

        this.stats = new ArrayList<>();
        if (o.has("stats") && o.get("stats").isJsonArray()) {
            for (JsonElement el : o.getAsJsonArray("stats")) {
                stats.add(parseStat(el));
            }
        }

        this.skills = new ArrayList<>();
        addSkills(o.get("passive"), true);
        addSkills(o.get("skill"), false);
        for (SkillInfo k : skills) {
            if (!k.passive() || k.id() == null) {
                continue;
            }
            Passive type = Passive.byId(k.id());
            if (type == null) {
                problems.add("unknown passive id '" + k.id() + "'");
                continue;
            }
            for (String key : k.values().keySet()) {
                if (!type.defaults.containsKey(key)) {
                    problems.add("unknown value '" + key + "' in passive '" + k.id() + "' (expected one of " + type.defaults.keySet() + ")");
                }
            }
            passives.put(type, new ActivePassive(type, k));
        }
    }

    /** 객체 하나 또는 객체 배열. */
    private void addSkills(@Nullable JsonElement el, boolean passive) {
        if (el instanceof JsonArray arr) {
            arr.forEach(e -> addSkills(e, passive));
        } else if (el instanceof JsonObject obj && obj.size() > 0) {
            skills.add(parseSkill(obj, passive));
        }
    }

    public static ClassDefinition parse(String id, String json) {
        return new ClassDefinition(id, JsonParser.parseString(json).getAsJsonObject());
    }

    public static ClassDefinition parse(String id, JsonObject o) {
        return new ClassDefinition(id, o);
    }

    // ------------------------------------------------------------------ 장비

    public ItemStack mainHandStack() {
        return ItemSpec.parse(mainHand);
    }

    public ItemStack offHandStack() {
        return ItemSpec.parse(offHand);
    }

    public List<ItemStack> armorStacks() {
        return stacks(armor);
    }

    public List<ItemStack> itemStacks() {
        return stacks(items);
    }

    /** 직업 이름 옆 아이콘. icon → 주 손 → 첫 방어구 → 첫 아이템 → 책. */
    public ItemStack iconStack() {
        ItemStack s = ItemSpec.parse(icon);
        if (s.isEmpty()) {
            s = mainHandStack();
        }
        if (s.isEmpty() && !armor.isEmpty()) {
            s = ItemSpec.parse(armor.get(0));
        }
        if (s.isEmpty() && !items.isEmpty()) {
            s = ItemSpec.parse(items.get(0));
        }
        if (s.isEmpty()) {
            s = new ItemStack(Items.BOOK);
        }
        s.setCount(1);
        return s;
    }

    /** 서버 로드 시 아이템 문자열을 모두 검사해 problems 에 쌓는다. */
    public void validateItems() {
        check("icon", icon);
        check("main_hand", mainHand);
        check("off_hand", offHand);
        armor.forEach(s -> check("armor", s));
        slots.forEach(s -> check("slot " + s.slot(), s.item()));
        items.forEach(s -> check("items", s));
        for (SkillInfo k : skills) {
            check("skill icon", k.icon());
        }
        for (AttributeEntry a : attributes) {
            if (a.resolve() == null) {
                problems.add("unknown attribute '" + a.attribute() + "'");
            }
        }
    }

    private void check(String field, @Nullable String spec) {
        if (spec == null || spec.isBlank()) {
            return;
        }
        try {
            ItemSpec.parseOrThrow(spec);
        } catch (IllegalArgumentException e) {
            problems.add(field + ": " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ 표시

    /** "능력치 변화" 칸에 그릴 줄. stats 가 없으면 attributes 에서 자동으로 만든다. */
    public List<StatLine> displayStats() {
        if (!stats.isEmpty()) {
            return stats;
        }
        List<StatLine> out = new ArrayList<>();
        for (AttributeEntry a : attributes) {
            out.add(new StatLine(attributeName(a), Component.literal(formatValue(a)), a.value() >= 0));
        }
        return out;
    }

    /** Shift 를 누르고 있을 때 보여 줄 정확한 수치. */
    public List<StatLine> exactStats() {
        List<StatLine> out = new ArrayList<>();
        for (AttributeEntry a : attributes) {
            out.add(new StatLine(attributeName(a), Component.literal(formatValue(a)), a.value() >= 0));
        }
        return out;
    }

    private static Component attributeName(AttributeEntry a) {
        Attribute attr = a.resolve();
        return attr == null ? Component.literal(a.attribute().toString()) : Component.translatable(attr.getDescriptionId());
    }

    private static String formatValue(AttributeEntry a) {
        double v = a.value();
        String sign = v >= 0 ? "+" : "-";
        double abs = Math.abs(v);
        if (a.operation() == AttributeModifier.Operation.ADDITION) {
            return sign + trim(abs);
        }
        return sign + trim(abs * 100) + "%";
    }

    private static String trim(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-6) {
            return Long.toString(Math.round(v));
        }
        return String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ------------------------------------------------------------------ 해석

    @Nullable
    private AttributeEntry parseAttribute(String raw) {
        int eq = raw.lastIndexOf('=');
        if (eq <= 0) {
            problems.add("bad attribute '" + raw + "' (expected attribute=value[:operation])");
            return null;
        }
        ResourceLocation rl = ResourceLocation.tryParse(raw.substring(0, eq).trim());
        String rest = raw.substring(eq + 1).trim();
        AttributeModifier.Operation op = AttributeModifier.Operation.ADDITION;
        int colon = rest.indexOf(':');
        if (colon >= 0) {
            String opText = rest.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
            rest = rest.substring(0, colon).trim();
            switch (opText) {
                case "addition", "add" -> op = AttributeModifier.Operation.ADDITION;
                case "multiply_base" -> op = AttributeModifier.Operation.MULTIPLY_BASE;
                case "multiply_total" -> op = AttributeModifier.Operation.MULTIPLY_TOTAL;
                default -> {
                    problems.add("unknown operation '" + opText + "' in '" + raw + "'");
                    return null;
                }
            }
        }
        if (rl == null) {
            problems.add("bad attribute id in '" + raw + "'");
            return null;
        }
        try {
            return new AttributeEntry(rl, Double.parseDouble(rest), op, raw);
        } catch (NumberFormatException e) {
            problems.add("bad number in '" + raw + "'");
            return null;
        }
    }

    // "&a+2 검 피해" → 값 "+2" (초록), 이름 "검 피해"
    private static final Pattern STAT_LINE = Pattern.compile("^((?:[&§][0-9a-fk-orA-FK-OR])*)\\s*([+\\-−]?[0-9][^\\s]*)\\s+(.+)$");

    private static StatLine parseStat(JsonElement el) {
        if (el.isJsonObject()) {
            JsonObject o = el.getAsJsonObject();
            Boolean good = o.has("good") ? o.get("good").getAsBoolean() : null;
            return new StatLine(TextUtil.text(o.get("label")), TextUtil.text(o.get("value")), good);
        }
        String raw = el.getAsString();
        Matcher m = STAT_LINE.matcher(raw.trim());
        if (m.matches()) {
            String codes = m.group(1).toLowerCase(Locale.ROOT);
            String value = m.group(2);
            Boolean good = codes.contains("a") || codes.contains("2") ? Boolean.TRUE
                    : codes.contains("c") || codes.contains("4") ? Boolean.FALSE
                    : value.startsWith("+") ? Boolean.TRUE
                    : value.startsWith("-") || value.startsWith("−") ? Boolean.FALSE : null;
            return new StatLine(Component.literal(TextUtil.colorCodes(m.group(3))), Component.literal(value), good);
        }
        return new StatLine(Component.literal(TextUtil.colorCodes(raw)), Component.empty(), null);
    }

    private static SkillInfo parseSkill(JsonObject o, boolean passive) {
        int stacks = o.has("stacks") ? safeInt(o.get("stacks")) : 0;
        return new SkillInfo(str(o, "id", null), TextUtil.text(o.get("name")), TextUtil.text(o.get("description")),
                str(o, "icon", null), TextUtil.parseDuration(o.get("cooldown")), stacks, passive, bool(o, "drawback", false), numbers(o.get("values")));
    }

    private static Map<String, Double> numbers(@Nullable JsonElement el) {
        Map<String, Double> out = new LinkedHashMap<>();
        if (el instanceof JsonObject obj) {
            for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                // 숫자가 아니면 여기서 예외가 나고, 파일 오류로 보고된다.
                out.put(e.getKey(), e.getValue().getAsDouble());
            }
        }
        return out;
    }

    private static List<ItemStack> stacks(List<String> specs) {
        List<ItemStack> out = new ArrayList<>();
        for (String s : specs) {
            ItemStack st = ItemSpec.parse(s);
            if (!st.isEmpty()) {
                out.add(st);
            }
        }
        return out;
    }

    private static String str(JsonObject o, String key, @Nullable String def) {
        JsonElement el = o.get(key);
        return el == null || el.isJsonNull() || !el.isJsonPrimitive() ? def : el.getAsString();
    }

    private static boolean bool(JsonObject o, String key, boolean def) {
        JsonElement el = o.get(key);
        try {
            return el == null || el.isJsonNull() ? def : el.getAsBoolean();
        } catch (Exception e) {
            return def;
        }
    }

    private static int safeInt(JsonElement el) {
        try {
            return el.getAsInt();
        } catch (Exception e) {
            return 0;
        }
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        JsonElement el = o.get(key);
        if (el instanceof JsonArray arr) {
            for (JsonElement e : arr) {
                if (e.isJsonPrimitive() && !e.getAsString().isBlank()) {
                    out.add(e.getAsString());
                }
            }
        } else if (el != null && el.isJsonPrimitive() && !el.getAsString().isBlank()) {
            out.add(el.getAsString());
        }
        return out;
    }
}
