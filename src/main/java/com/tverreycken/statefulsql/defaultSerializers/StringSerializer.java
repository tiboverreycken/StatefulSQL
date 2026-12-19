package com.tverreycken.statefulsql.defaultSerializers;

import com.tverreycken.statefulsql.SQLSerializer;


public class StringSerializer extends SQLSerializer {
    public StringSerializer (Class type) {
        super(type);
    }

    @Override
    public String serialize(Object value) {
        return (String) value;
    }

    @Override
    public Object deserialize(String value) {
        return value;
    }
}
