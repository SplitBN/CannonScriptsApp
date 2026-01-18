package dev.splityosis.cannonscriptsapp.core.meta;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Param {
    String label() default "";
    double min() default Double.NEGATIVE_INFINITY;
    double max() default Double.POSITIVE_INFINITY;
    double step() default 0.0;
    String unit() default "";
    int order() default 0;
    String help() default "";
}
