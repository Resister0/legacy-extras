package io.github.resister.potpvputils.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// On/off setting in the Nexus Classic settings screen (same attributes as the OneConfig version, so the config class
// stays the same as in the OneClient edition)
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Switch {
	String title();

	String description() default "";

	String subcategory() default "General";
}
