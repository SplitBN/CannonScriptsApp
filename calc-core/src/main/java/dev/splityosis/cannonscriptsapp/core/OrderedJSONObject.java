package dev.splityosis.cannonscriptsapp.core;

import org.json.JSONObject;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;

public class OrderedJSONObject extends JSONObject {

    public OrderedJSONObject() {
        super();
        try {
            Field field = JSONObject.class.getDeclaredField("map");
            field.setAccessible(true);
            field.set(this, new LinkedHashMap<>());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
