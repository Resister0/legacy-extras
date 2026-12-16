package io.github.resister.potpvputils.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Pick one of a few texts (String field); the button cycles through them
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Dropdown {
	String title();

	String description() default "";

	String subcategory() default "General";

	String[] options();
}
