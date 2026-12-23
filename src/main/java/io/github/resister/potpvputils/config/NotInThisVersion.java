package io.github.resister.potpvputils.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// A setting that does nothing on this Minecraft version. Its saved value is kept (the same settings file is used by the
// builds for other versions), the settings screen shows it greyed out with the reason, and the OneConfig page leaves it out.
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface NotInThisVersion {
	String value();
}
