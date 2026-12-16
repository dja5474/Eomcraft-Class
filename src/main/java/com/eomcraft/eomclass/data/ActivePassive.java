package com.eomcraft.eomclass.data;

/** 직업 파일에 적힌 패시브 하나와 그 수치. */
public record ActivePassive(Passive type, ClassDefinition.PassiveInfo info) {
    public double get(String key) {
        Double v = info.values().get(key);
        if (v == null) {
            v = type.defaults.get(key);
        }
        if (v == null) {
            throw new IllegalArgumentException("No value '" + key + "' in passive " + type.id);
        }
        return v;
    }

    /** 초로 적힌 값을 틱으로. */
    public int ticks(String key) {
        return (int) Math.round(get(key) * 20);
    }

    public int count(String key) {
        return (int) Math.round(get(key));
    }
}
