package sk.iway.iwcm.components.ai.tools;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Navigation for records returned by a creation handler, or by a DataTable controller's standard creates. */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface AiToolResultLink {
    /** Admin URL containing the placeholder {id}, for example /admin/v9/users/user-list/?id={id}. */
    String value();
    /** Name of the identifier in each returned row. */
    String idField() default "id";
    /** Excludes IDs supplied in the request when a DataTable create can update an existing row. */
    boolean excludeSubmittedIds() default false;
    /** Permission required to open the destination, if applicable. */
    String permission() default "";
    /** Additional positive record identifier, supplied as queryParameter=responseField when present. */
    String optionalQueryId() default "";
    /** Optional localized receipt, with {status} replaced by the uppercase value of statusField. */
    String labelKey() default "";
    String statusField() default "";
}
