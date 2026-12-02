package sk.iway.iwcm.sync;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Prevents the XML importer from calling this accessor. On a setter it excludes the
 * property from import. On a getter it disables default-value references from old archives.
 * The JavaBeans exporter can still write the property.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface XmlImportIgnore {}
