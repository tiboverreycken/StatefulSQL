package com.tverreycken.statefulsql.defaultSerializers;

import com.tverreycken.statefulsql.SQLSerializer;

public class BoolSerializer extends SQLSerializer {
    public BoolSerializer(Class type) {
        super(type);
    }

    @Override
    public String serialize(Object value) {
        return value.toString();
    }

    @Override
    public Object deserialize(String value) {
        return Boolean.valueOf(value);
    }
}
