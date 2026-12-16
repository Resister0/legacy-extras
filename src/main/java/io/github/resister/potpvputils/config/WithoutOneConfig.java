package io.github.resister.potpvputils.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// A setting that only means something when OneConfig isn't there (for example the Cooldowns position: with OneConfig
// the HUD editor places it). Hidden in Nexus Classic's own screen when OneConfig is loaded, and not on the OneConfig page.
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface WithoutOneConfig {
}
