package dev.splityosis.cannonscriptsapp.app.util;

import dev.splityosis.cannonscriptsapp.core.ResultList;
import org.json.JSONObject;

import java.util.function.Consumer;

public class AppResultList extends ResultList {
    private final Consumer<JSONObject> onAdd;
    public AppResultList(Consumer<JSONObject> onAdd) { this.onAdd = onAdd; }
    @Override
    public void addResult(JSONObject jo) {
        super.addResult(jo);
        if (onAdd != null) onAdd.accept(jo);
    }
}
