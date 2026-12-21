package sk.iway.iwcm.system.datatable.settings.customfields.jpa;

import java.lang.reflect.Field;

import org.springframework.beans.BeanWrapperImpl;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.system.adminlog.AuditEntityListener;
import sk.iway.iwcm.system.annotations.IsEntity;
import sk.iway.iwcm.system.datatable.DataTableColumnType;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.datatable.settings.customfields.rest.CustomFieldsService;

/**
 * DTO used to pass entity identification data for custom fields lookup.
 *
 * <p>It can be created directly from class name and entity ID, or from an entity-like object.
 * It uses {@code groupId} for {@link GroupDetails} and {@code tempId} for {@link TemplateDetails}.
 * For other classes it looks for an {@link Id} field, then a {@link DataTableColumnType#ID} column.
 * It also reads the optional property configured in {@link CustomFieldsService#BONUS_PARAMS}.</p>
 */
public class CustomFieldsSearchDto {

    private static final long EMPTY_ENTITY_ID = -1L;

    private String className;
    private String entityIdColumnName;
    private Long entityId = EMPTY_ENTITY_ID;
    private Object bonusParam;

    public CustomFieldsSearchDto(String className, Long entityId) {
        this.className = className;
        if(entityId == null) this.entityId = EMPTY_ENTITY_ID;
        else this.entityId = entityId;
    }

    public CustomFieldsSearchDto(String className, Integer entityId) {
        this.className = className;
        if(entityId == null) this.entityId = EMPTY_ENTITY_ID;
        else this.entityId = entityId.longValue();
    }

    public CustomFieldsSearchDto(Object object) {
        if(isLikeEntity(object) == false) {
            Logger.warn(CustomFieldsSearchDto.class, "Provided object is not like an entity, cannot extract class name and id. Object class: " + (object != null ? object.getClass().getName() : "null"));
            return;
        }

        Class<?> objectClass = object.getClass();
        this.className = objectClass.getName();
        this.entityIdColumnName = getIdColumnName(objectClass);

        if(Tools.isEmpty(this.entityIdColumnName)) {
            Logger.error(CustomFieldsSearchDto.class, "Object of of class " + objectClass.getName() + " do not have ID column.");
        }

        try {
            BeanWrapperImpl bw = new BeanWrapperImpl(object);
            Object extractValue = bw.getPropertyValue(entityIdColumnName);
            if(extractValue instanceof Number entityIdValue) {
                this.entityId = entityIdValue.longValue();
            }
        } catch (Exception ex) {
            Logger.error(CustomFieldsSearchDto.class, "Could not extract entity id from object of class " + objectClass.getName() + " using ID field '" + entityIdColumnName + "'.", ex);
        }

        String bonusParamName = CustomFieldsService.BONUS_PARAMS.get(this.className);
        if(Tools.isNotEmpty(bonusParamName)) {
            // Try to get and set bonus param.
            try {
                BeanWrapperImpl bw = new BeanWrapperImpl(object);
                this.bonusParam = bw.getPropertyValue(bonusParamName);
            } catch (Exception ex) {
                Logger.error(CustomFieldsSearchDto.class, "Could not extract bonus param '" + bonusParamName + "' from object of class " + objectClass.getName(), ex);
            }
        }
    }

    /**
     * Checks whether the provided object looks like a domain entity candidate.
     *
     * <p>Accepts objects whose class has an {@link Entity} or {@link IsEntity} annotation
     * or whose ID property can be resolved by {@link #getIdColumnName(Class)}.</p>
     *
     * @param obj object to verify
     * @return {@code true} when the object is a non-null, non-primitive-like candidate
     */
    private boolean isLikeEntity(Object obj) {
        if (obj == null) {
            return false;
        }

        Class<?> clazz = obj.getClass();

        if(clazz.isPrimitive()
                || clazz.isEnum()
                || clazz == String.class
                || clazz == Boolean.class
                || clazz == Character.class
                || Number.class.isAssignableFrom(clazz)) {
            return false;
        }

        return clazz.isAnnotationPresent(Entity.class)   ||
               clazz.isAnnotationPresent(IsEntity.class) ||
               getIdColumnName(clazz) != null;
    }

    /**
     * Resolves the bean property used for record-specific overrides. Folders and
     * templates use their legacy keys. For other rows, a persisted {@link Id}
     * on either the class or its direct parent takes precedence over a
     * {@link DataTableColumnType#ID} column used by the editor.
     *
     * @param entityClass concrete class of the editor row
     * @return ID property name, or {@code null} if only class-wide lookup is available
     */
    private String getIdColumnName(Class<?> entityClass) {
        if(GroupDetails.class.isAssignableFrom(entityClass)) return "groupId";
        if(TemplateDetails.class.isAssignableFrom(entityClass)) return "tempId";

        Field[] fields = AuditEntityListener.getDeclaredFieldsTwoLevels(entityClass);
        for (Field field : fields) {
            if (field.isAnnotationPresent(Id.class)) {
                return field.getName();
            }
        }

        for (Field field : fields) {
            DataTableColumn dataTableColumn = field.getAnnotation(DataTableColumn.class);
            if(dataTableColumn == null) continue;

            for(DataTableColumnType inputType : dataTableColumn.inputType()) {
                if(inputType == DataTableColumnType.ID) {
                    return field.getName();
                }
            }
        }

        return null;
    }

    public boolean isValid() {
        return Tools.isNotEmpty(className);
    }

    public String getClassName() {
        return className;
    }

    public Long getEntityId() {
        return entityId;
    }

    public String getEntityIdColumnName() {
        return entityIdColumnName;
    }

    public Object getBonusParam() {
        return bonusParam;
    }

    public void setBonusParam(Object bonusParam) {
        this.bonusParam = bonusParam;
    }
}
