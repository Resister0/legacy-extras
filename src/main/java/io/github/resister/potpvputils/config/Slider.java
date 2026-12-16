package io.github.resister.potpvputils.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Number setting (int or float field)
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Slider {
	String title();

	String description() default "";

	String subcategory() default "General";

	float min();

	float max();

	float step() default 1;
}
