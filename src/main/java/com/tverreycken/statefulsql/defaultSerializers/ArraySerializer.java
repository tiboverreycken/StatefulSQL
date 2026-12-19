package com.tverreycken.statefulsql.defaultSerializers;

import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.SQLSerializer;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;


public class ArraySerializer extends SQLSerializer {
    public ArraySerializer(Class type) {
        super(type);
    }

    @Override
    public String serialize(Object value) {
        List<Object> list = new ArrayList<>();

        int length = Array.getLength(value);
        for (int i = 0; i < length; i++) {
            list.add(Array.get(value, i));
        }

        return DatabaseSingleton.getInstance().getSerializeManager().serialize(List.class, list);
    }

    @Override
    public Object deserialize(String value) {
        List<Object> list = DatabaseSingleton.getInstance().getSerializeManager().deserialize(List.class, value);
        return list.toArray();
    }
}
