package com.tverreycken.statefulsql.defaultSerializers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.SQLSerializer;

import java.util.HashMap;
import java.util.Map;

public class MapSerializer extends SQLSerializer {


    public MapSerializer(Class<?> type) {
        super(type);
    }

    @Override
    public String serialize(Object value) {

        if (!(value instanceof Map<?, ?> mapFull)){
            throw new RuntimeException("Some weird serialization error for MAP");
        }


        Map<String, String> map = new HashMap<>();

        for(Map.Entry<?, ?> entry: mapFull.entrySet()){
            String sKey = DatabaseSingleton.getInstance().getSerializeManager().serialize(entry.getKey().getClass(), entry.getKey());

            String sVal = null;
            if (entry.getValue() != null){
                sVal = DatabaseSingleton.getInstance().getSerializeManager().serialize(entry.getValue().getClass(), entry.getValue());
            }

            map.put(sKey, sVal);
        }

        ObjectMapper mapper = new ObjectMapper();

        if (map.isEmpty()){
            try{
                return mapper.writeValueAsString(map);
            }catch (Exception e){
                throw new RuntimeException("WEIRD ISSUE MAP");
            }
        }


        Map.Entry<?, ?> firstEntry = mapFull.entrySet().iterator().next();

        Class<?> keyClass = firstEntry.getKey().getClass();

        // When all values are null, the type is Object
        Class<?> valueClass = Object.class;
        for (Object mapValue: mapFull.values()){
            if (mapValue != null){
                valueClass = mapValue.getClass();
                break;
            }
        }

        map.put("autoFlushKeyClass", keyClass.getName());
        map.put("autoFlushValueClass", valueClass.getName());

        try{
            return mapper.writeValueAsString(map);
        }catch (Exception e){
            throw new RuntimeException("WEIRD ISSUE MAP");
        }
    }

    @Override
    public Object deserialize(String value) {
        ObjectMapper mapper = new ObjectMapper();

        try {
            Map<String, String> stringMap = mapper.readValue(
                    value,
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String, String>>() {}
            );

            if(stringMap.isEmpty()){
                return new HashMap<>();
            }

            Map<Object, Object> result = new HashMap<>();

            Class<?> keyClass = Class.forName(stringMap.get("autoFlushKeyClass"));
            Class<?> valueClass = Class.forName(stringMap.get("autoFlushValueClass"));

            for (Map.Entry<String, String> entry : stringMap.entrySet()) {
                if(entry.getKey().equals("autoFlushKeyClass") || entry.getKey().equals("autoFlushValueClass")){
                    continue;
                }

                Object key = DatabaseSingleton.getInstance()
                        .getSerializeManager().deserialize(keyClass, entry.getKey());

                Object val = DatabaseSingleton.getInstance()
                        .getSerializeManager().deserialize(valueClass, entry.getValue());

                result.put(key, val);
            }

            return result;

        } catch (Exception e) {
            throw new RuntimeException("MAP DESERIALIZATION FAILED", e);
        }
    }
}
