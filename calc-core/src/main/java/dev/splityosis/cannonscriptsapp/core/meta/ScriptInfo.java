package dev.splityosis.cannonscriptsapp.core.meta;
import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ScriptInfo {
    String name() default "";
    String description() default "";
    String author() default "";
    String version() default "";
}
