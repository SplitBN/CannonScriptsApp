package dev.splityosis.cannonscriptsapp.app.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.lang.annotation.Annotation;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.Supplier;

public final class ParamPaneBuilder {

    // ----- Data passed back to ScriptTab -----

    public static final class FieldBinding {
        public final Field field;
        public final Node node;
        public final Supplier<Object> extractor;
        public FieldBinding(Field field, Node node, Supplier<Object> extractor) {
            this.field = field; this.node = node; this.extractor = extractor;
        }
    }

    public static final class BuiltPane {
        public final Node node;
        public final List<FieldBinding> bindings;
        public BuiltPane(Node node, List<FieldBinding> bindings) {
            this.node = node; this.bindings = bindings;
        }
    }

    // ----- Layout constants -----

    private static final int INPUT_VGAP   = 18; // spacing between different inputs
    private static final int LIST_ROW_GAP = 8;  // spacing between list rows
    private static final int INNER_GAP    = 4;  // compact gap inside complex rows (Vector3 x/y/z)

    // ===== Build =====

    public BuiltPane build(Object prototype) {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(INPUT_VGAP);
        grid.setPadding(new Insets(8));
        grid.setBackground(Background.EMPTY);
        grid.setStyle("-fx-background-color: transparent;");

        List<FieldBinding> bindings = new ArrayList<>();
        int row = 0;

        for (Field f : publicInstanceFieldsOf(prototype.getClass())) {
            f.setAccessible(true);

            Node labelNode = buildLabelNode(f);
            GridPane.setValignment(labelNode, VPos.TOP);

            Object defVal;
            try { defVal = f.get(prototype); } catch (Exception e) { defVal = null; }

            Editor ed = editorForField(f, defVal);
            bindings.add(new FieldBinding(f, ed.node, ed.extractor));

            grid.add(labelNode, 0, row);
            grid.add(ed.node, 1, row);
            row++;
        }

        ScrollPane sp = new ScrollPane(grid);
        sp.setFitToWidth(true);
        sp.setBackground(Background.EMPTY);
        sp.setStyle("-fx-background-color: transparent;");

        return new BuiltPane(sp, bindings);
    }

    // ===== Label + @Param =====

    private record ParamMeta(String label, String help) {}

    private Node buildLabelNode(Field f) {
        ParamMeta meta = resolveParamMeta(f);
        String labelText = (meta.label != null && !meta.label.isBlank()) ? meta.label : f.getName();

        Label name = new Label(labelText);
        name.getStyleClass().add("param-label");

        if (meta.help != null && !meta.help.isBlank()) {
            Label q = new Label("?");
            q.getStyleClass().add("help-icon");

            // make the hover target easy to hit
            q.setMinSize(22, 22);
            q.setPrefSize(22, 22);
            q.setAlignment(Pos.CENTER);
            q.setPickOnBounds(true);
            q.setMouseTransparent(false);

            Tooltip tt = new Tooltip(meta.help);
            // default delays are OK; JavaFX tooltips support scientific notation in strings by default
            q.setTooltip(tt);

            HBox hb = new HBox(6, name, q);
            hb.setAlignment(Pos.TOP_LEFT);
            return hb;
        }
        return name;
    }

    private ParamMeta resolveParamMeta(Field f) {
        // 1) Try core annotation directly (same loader)
        try {
            ClassLoader cl = f.getDeclaringClass().getClassLoader();
            Class<?> annClass = Class.forName(
                    "dev.splityosis.cannonscriptsapp.core.meta.Param", false, cl);
            @SuppressWarnings("unchecked")
            Annotation a = f.getAnnotation((Class<? extends Annotation>) annClass);
            if (a != null) {
                String label = invokeString(a, "label");
                String help  = firstNonBlank(
                        invokeString(a, "help"),
                        invokeString(a, "value") // alias
                );
                return new ParamMeta(label, help);
            }
        } catch (Throwable ignored) {}

        // 2) Fallback: any annotation named "Param" (handles shaded/relocated)
        for (Annotation a : f.getAnnotations()) {
            if (!"Param".equals(a.annotationType().getSimpleName())) continue;
            String label = firstNonBlank(
                    invokeString(a, "label"),
                    invokeString(a, "name")
            );
            String help = firstNonBlank(
                    invokeString(a, "help"),
                    invokeString(a, "description"),
                    invokeString(a, "desc"),
                    invokeString(a, "tooltip"),
                    invokeString(a, "value"),
                    invokeString(a, "explain")
            );
            if ((label != null && !label.isBlank()) || (help != null && !help.isBlank())) {
                return new ParamMeta(label, help);
            }
        }
        return new ParamMeta(null, null);
    }

    private static String invokeString(Annotation a, String method) {
        try {
            Object v = a.annotationType().getMethod(method).invoke(a);
            return v != null ? String.valueOf(v) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }
    private static String firstNonBlank(String... vals) {
        for (String s : vals) if (s != null && !s.isBlank()) return s;
        return null;
    }

    // ===== Editor selection =====

    private record Editor(Node node, Supplier<Object> extractor) {}

    private Editor editorForField(Field f, Object defVal) {
        Class<?> t = f.getType();

        // Lists
        if (List.class.isAssignableFrom(t)) {
            Class<?> elemType = resolveListElementType(f, defVal);
            if (elemType == null) elemType = Object.class;
            return listEditor(elemType, asList(defVal));
        }

        // Scalars
        if (t == int.class || t == Integer.class)       return intEditor(defVal);
        if (t == double.class || t == Double.class)     return doubleEditor(defVal);
        if (t == boolean.class || t == Boolean.class)   return booleanEditor(defVal);
        if (t == String.class)                          return stringEditor(defVal);

        // Vector3-like (shaded-safe)
        if (looksLikeVector3(t)) return vector3Editor(t, defVal);

        // Fallback: plain text
        return stringEditor(defVal);
    }

    // ===== List<T> editor: card + index chips + bottom +Add =====

    private Editor listEditor(Class<?> elemType, List<?> def) {
        VBox card = new VBox(LIST_ROW_GAP);          // rows + bottom bar
        card.getStyleClass().add("list-block");
        card.setFillWidth(true);

        VBox rows = new VBox(LIST_ROW_GAP);
        rows.getStyleClass().add("list-rows");

        // Existing values
        if (def != null) {
            for (Object v : def) rows.getChildren().add(buildRow(elemType, v));
        }
        if (rows.getChildren().isEmpty()) {
            rows.getChildren().add(buildRow(elemType, null));
        }

        // Bottom bar with + Add
        Button add = new Button("+ Add");
        add.getStyleClass().add("add-btn");
        add.setOnAction(e -> {
            rows.getChildren().add(buildRow(elemType, null));
            refreshIndices(rows);
        });
        HBox bottomBar = new HBox(add);
        bottomBar.setAlignment(Pos.CENTER_LEFT);

        card.getChildren().addAll(rows, bottomBar);
        refreshIndices(rows);

        Supplier<Object> ex = () -> {
            List<Object> out = new ArrayList<>();
            for (Node n : rows.getChildren()) {
                Row r = (Row) n.getUserData();
                out.add(r.extractor.get());
            }
            return out;
        };
        return new Editor(card, ex);
    }

    private static final class Row {
        final Label indexChip;
        final Node editorNode;
        final Supplier<Object> extractor;
        Row(Label indexChip, Node editorNode, Supplier<Object> extractor) {
            this.indexChip = indexChip; this.editorNode = editorNode; this.extractor = extractor;
        }
    }

    private Node buildRow(Class<?> elemType, Object defVal) {
        HBox row = new HBox(8);
        row.getStyleClass().add("list-row");
        row.setAlignment(Pos.CENTER_LEFT);

        Label idx = new Label("1");
        idx.getStyleClass().add("index-chip");

        Editor ed;
        if (looksLikeVector3(elemType)) {
            ed = vector3Editor(elemType, defVal, true); // compact inside
        } else if (elemType == Integer.class || elemType == int.class) {
            ed = intEditor(defVal);
        } else if (elemType == Double.class || elemType == double.class || Number.class.isAssignableFrom(elemType)) {
            ed = doubleEditor(defVal);
        } else {
            ed = stringEditor(defVal);
        }

        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);

        Button remove = new Button("−");
        remove.getStyleClass().add("row-remove");
        remove.setOnAction(e -> {
            VBox rows = (VBox) row.getParent(); // capture before remove
            rows.getChildren().remove(row);
            refreshIndices(rows);
        });

        row.getChildren().addAll(idx, ed.node, spacer, remove);

        Row r = new Row(idx, ed.node, ed.extractor);
        row.setUserData(r);
        return row;
    }

    private void refreshIndices(VBox rows) {
        if (rows == null) return;
        int i = 1;
        for (Node n : rows.getChildren()) {
            Row r = (Row) n.getUserData();
            if (r != null) r.indexChip.setText(String.valueOf(i));
            i++;
        }
    }

    // ===== Scalar editors =====

    private Editor intEditor(Object defVal) {
        TextField tf = new TextField(defVal != null ? String.valueOf(((Number)defVal).intValue()) : "");
        tf.setPromptText("int");
        Supplier<Object> ex = () -> parseIntFlexible(tf.getText());
        return new Editor(tf, ex);
    }

    private Editor doubleEditor(Object defVal) {
        String txt = "";
        if (defVal instanceof Number n) txt = stripTrailingZeros(n.doubleValue());
        TextField tf = new TextField(txt);
        tf.setPromptText("double (append 'f' for float)");
        Supplier<Object> ex = () -> parseFlexibleDouble(tf.getText());
        return new Editor(tf, ex);
    }

    private Editor booleanEditor(Object defVal) {
        CheckBox cb = new CheckBox();
        cb.setSelected(defVal instanceof Boolean b ? b : false);
        Supplier<Object> ex = cb::isSelected;
        return new Editor(cb, ex);
    }

    private Editor stringEditor(Object defVal) {
        TextField tf = new TextField(defVal != null ? String.valueOf(defVal) : "");
        Supplier<Object> ex = tf::getText;
        return new Editor(tf, ex);
    }

    // ===== Vector3-like (shaded-safe) =====

    private Editor vector3Editor(Class<?> vecClass, Object defVal) { return vector3Editor(vecClass, defVal, false); }

    private Editor vector3Editor(Class<?> vecClass, Object defVal, boolean compact) {
        double[] xyz = readVector3(defVal);

        TextField tx = new TextField(xyz != null ? stripTrailingZeros(xyz[0]) : "");
        TextField ty = new TextField(xyz != null ? stripTrailingZeros(xyz[1]) : "");
        TextField tz = new TextField(xyz != null ? stripTrailingZeros(xyz[2]) : "");
        tx.setPromptText("x (append 'f' for float)");
        ty.setPromptText("y (append 'f' for float)");
        tz.setPromptText("z (append 'f' for float)");

        int gap = compact ? INNER_GAP : 6;
        HBox box = new HBox(gap);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(new Label("x"), tx, new Label("y"), ty, new Label("z"), tz);

        Supplier<Object> ex = () -> newVector3(vecClass,
                parseFlexibleDouble(tx.getText()),
                parseFlexibleDouble(ty.getText()),
                parseFlexibleDouble(tz.getText())
        );
        return new Editor(box, ex);
    }

    // ===== Helpers =====

    private static List<Field> publicInstanceFieldsOf(Class<?> c) {
        List<Field> out = new ArrayList<>();
        for (Field f : c.getFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            out.add(f);
        }
        out.sort(Comparator.comparing(Field::getName));
        return out;
    }

    private static String stripTrailingZeros(double d) {
        String s = Double.toString(d);
        if (s.contains("E") || s.contains("e")) return s;
        if (s.endsWith(".0")) return s.substring(0, s.length()-2);
        return s;
    }

    // ====== NEW parsing that honors 'f' suffix and scientific notation ======

    private static Double parseFlexibleDouble(String s) {
        if (s == null || s.isBlank()) return 0.0;
        s = s.trim();
        // Accept trailing 'd'/'D' → parse as double
        if (s.endsWith("d") || s.endsWith("D")) {
            s = s.substring(0, s.length() - 1).trim();
            // Double.parseDouble supports scientific notation
            return Double.parseDouble(s);
        }
        // Accept trailing 'f'/'F' → parse as float, then widen to double to preserve float rounding
        if (s.endsWith("f") || s.endsWith("F")) {
            s = s.substring(0, s.length() - 1).trim();
            // Float.parseFloat supports scientific notation
            return (double) Float.parseFloat(s);
        }
        // Default: full-precision double (also supports scientific notation)
        return Double.parseDouble(s);
    }

    private static Integer parseIntFlexible(String s) {
        if (s == null || s.isBlank()) return 0;
        s = s.trim();
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            // fall back: parse as double/float and truncate (Java cast behavior)
            return parseFlexibleDouble(s).intValue();
        }
    }

    // ---- List<T> helpers ----
    private static Class<?> resolveListElementType(Field f, Object defVal) {
        try {
            Type gt = f.getGenericType();
            if (gt instanceof ParameterizedType p) {
                Type a0 = p.getActualTypeArguments()[0];
                if (a0 instanceof Class<?> c) return c;
            }
        } catch (Throwable ignored) {}
        List<?> list = asList(defVal);
        if (list != null && !list.isEmpty() && list.get(0) != null) return list.get(0).getClass();
        return null;
    }
    private static List<?> asList(Object v) { return (v instanceof List<?> l) ? l : null; }

    // ---- Vector3 detection & I/O (shaded-safe) ----
    private static boolean looksLikeVector3(Class<?> t) {
        if (!"Vector3".equals(t.getSimpleName())) return false;
        for (Constructor<?> c : t.getDeclaredConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length == 3 && isNum(p[0]) && isNum(p[1]) && isNum(p[2])) return true;
        }
        return true; // permissive; we'll try setters/fields if needed
    }
    private static boolean isNum(Class<?> c) {
        return c == double.class || c == Double.class
                || c == float.class  || c == Float.class
                || c == int.class    || c == Integer.class
                || Number.class.isAssignableFrom(c);
    }

    private static double[] readVector3(Object v) {
        if (v == null) return null;
        try {
            Method mx = v.getClass().getMethod("x");
            Method my = v.getClass().getMethod("y");
            Method mz = v.getClass().getMethod("z");
            return new double[] {
                    ((Number)mx.invoke(v)).doubleValue(),
                    ((Number)my.invoke(v)).doubleValue(),
                    ((Number)mz.invoke(v)).doubleValue()
            };
        } catch (NoSuchMethodException ignored) {
            try {
                Field fx = v.getClass().getField("x");
                Field fy = v.getClass().getField("y");
                Field fz = v.getClass().getField("z");
                return new double[] {
                        ((Number)fx.get(v)).doubleValue(),
                        ((Number)fy.get(v)).doubleValue(),
                        ((Number)fz.get(v)).doubleValue()
                };
            } catch (Throwable ignored2) { return null; }
        } catch (Throwable t) { return null; }
    }

    private static Object newVector3(Class<?> vecClass, double x, double y, double z) {
        try {
            Constructor<?> c = vecClass.getDeclaredConstructor(double.class, double.class, double.class);
            c.setAccessible(true);
            return c.newInstance(x, y, z);
        } catch (NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException ignored) {}

        try {
            Constructor<?> c = vecClass.getDeclaredConstructor(float.class, float.class, float.class);
            c.setAccessible(true);
            return c.newInstance((float)x, (float)y, (float)z);
        } catch (NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException ignored) {}

        try {
            Constructor<?> c = vecClass.getDeclaredConstructor(Number.class, Number.class, Number.class);
            c.setAccessible(true);
            return c.newInstance(x, y, z);
        } catch (NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException ignored) {}

        try {
            Constructor<?> c = vecClass.getDeclaredConstructor();
            c.setAccessible(true);
            Object o = c.newInstance();
            try { Field fx = vecClass.getField("x"); fx.set(o, x); } catch (Throwable ignored) {}
            try { Field fy = vecClass.getField("y"); fy.set(o, y); } catch (Throwable ignored) {}
            try { Field fz = vecClass.getField("z"); fz.set(o, z); } catch (Throwable ignored) {}
            return o;
        } catch (Throwable e) {
            throw new RuntimeException("Cannot construct " + vecClass.getName() + " with (x,y,z)");
        }
    }
}
