package dev.splityosis.cannonscriptsapp.core;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class ResultList {

    private List<JSONObject> results = new ArrayList<>();
    private Consumer<JSONObject> onAdd = jsonObject -> {};

    public ResultList() {
    }

    public List<JSONObject> getResults() {
        return Collections.unmodifiableList(results);
    }

    public void addResult(JSONObject result) {
        results.add(result);
        onAdd.accept(result);
    }

    public void setOnAdd(Consumer<JSONObject> onAdd) {
        this.onAdd = onAdd;
    }

    public int getSize() {
        return results.size();
    }
}
