package io.github.resister.potpvputils.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// A button that runs the annotated method (no parameters)
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Button {
	String title();

	String description() default "";

	String subcategory() default "General";

	String text() default "Run";
}
