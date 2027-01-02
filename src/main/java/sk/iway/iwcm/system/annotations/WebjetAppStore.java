package sk.iway.iwcm.system.annotations;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * Anotacia pre zobrazenie Spring komponenty v zozname aplikacii (appstore)
 * /docs/custom-apps/appstore/
 */
@Retention(RetentionPolicy.RUNTIME)
public @interface WebjetAppStore {
    String nameKey() default "";
    String descKey() default "";
    /** Documentation path without the language or .md extension, e.g. /redactor/apps/news/README. */
    String helpLink() default "";
    String imagePath() default "";
    String galleryImages() default "";
    String domainName() default "";
    boolean commonSettings() default true;
    boolean[] custom() default {};
    /** Identifies the app for permission checks and for the category settings ending in .apps and .featured. */
    String itemKey() default "";

    /** Distinguishes apps with the same itemKey. Category settings address a variant as itemKey:variant. */
    String variant() default "";

    String componentPath() default ""; //If this APP is for old JSP components enter path to JSP file, eg. /components/gallery/gallery.jsp
    String customHtml() default "";

    //hide app in appstore, but you can still edit params if app is inserted another way (eg. via PageBuilder block)
    boolean hideInAppstore() default false;
}
