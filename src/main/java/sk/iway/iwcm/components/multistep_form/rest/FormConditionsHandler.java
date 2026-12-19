package sk.iway.iwcm.components.multistep_form.rest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import jakarta.servlet.http.HttpServletRequest;
import javax.annotation.Nullable;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.multistep_form.jpa.ConditionType;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsConditionEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsConditionsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.JoinOperatorType;
import sk.iway.iwcm.components.multistep_form.jpa.OperatorType;

/**
 * Helper class to evaluate form item conditions (visibility and requirement) based on both session data (previous steps) and received JSON data (current step).
 * Provides methods to check if a field should be hidden or required, and to build JSON maps of conditions for frontend use.
 * Caches conditions for performance, with cache invalidation when conditions are updated.
 */
public class FormConditionsHandler {

    private static final String CACHE_KEY_PREFIX = "multistep_form.conditions.";
    private static final int CACHE_MINUTES = 10;

    private final FormItemsConditionsRepository formItemsConditionsRepository;
    private final FormItemsRepository formItemsRepository;

    private String formName;
    private HttpServletRequest request;
    private final Set<String> currentStepFields;
    private final Map<String, String> sessionDependencies = new HashMap<>();
    private final Map<String, List<FormItemsConditionEntity>> validationConditions = new HashMap<>();

    /** Returns the confirmed answers actually consulted by this validation's conditions. */
    Map<String, String> getSessionDependencies() {
        return new HashMap<>(sessionDependencies);
    }

    private static String getConditionsCacheKey(Long formItemId, ConditionType conditionType, Integer domainId) {
        return CACHE_KEY_PREFIX + domainId + "." + formItemId + "." + conditionType.name();
    }

    public static void clearConditionsCache(Long formItemId, Integer domainId) {
        if (formItemId == null || domainId == null) return;

        Cache cache = Cache.getInstance();
        cache.removeObject(getConditionsCacheKey(formItemId, ConditionType.VISIBILITY, domainId), true);
        cache.removeObject(getConditionsCacheKey(formItemId, ConditionType.REQUIREMENT, domainId), true);
    }

    /**
     * Deletes visibility and requirement conditions owned by removed fields and evicts their caches.
     *
     * @param formItemIds database IDs of the removed fields, not logical IDs referenced by conditions
     * @param domainId domain owning the fields
     */
    public static void deleteItemConditions(List<Long> formItemIds, Integer domainId) {
        if (formItemIds.isEmpty()) return;

        getConditionsRepository().deleteAllByFormItemIdInAndDomainId(formItemIds, domainId);
        for (Long formItemId : formItemIds) clearConditionsCache(formItemId, domainId);
    }

    /**
     * Deletes all conditions of a removed form, including conditions whose owning fields no longer exist.
     *
     * @param formName name of the removed form
     * @param domainId domain owning the form
     */
    public static void deleteFormConditions(String formName, Integer domainId) {
        deleteFormConditions(formName, domainId, getConditionsRepository());
    }

    /**
     * Deletes form conditions and evicts their caches using the caller's repository.
     *
     * @param formName name of the removed form
     * @param domainId domain owning the form
     * @param repository repository used to find condition owners and delete their conditions
     */
    public static void deleteFormConditions(String formName, Integer domainId, FormItemsConditionsRepository repository) {
        List<Long> formItemIds = repository.findConditionOwnerIds(formName, domainId);
        repository.deleteAllByFormNameAndDomainId(formName, domainId);
        for (Long formItemId : formItemIds) clearConditionsCache(formItemId, domainId);
    }

    private static FormItemsConditionsRepository getConditionsRepository() {
        FormItemsConditionsRepository repository = Tools.getSpringBean("formItemsConditionsRepository", FormItemsConditionsRepository.class);
        if (repository == null) throw new IllegalStateException("FormConditionsHandler was not able to obtain FormItemsConditionsRepository");
        return repository;
    }

    public FormConditionsHandler(String formName, HttpServletRequest request) {
        this(formName, request, null);
    }

    FormConditionsHandler(String formName, HttpServletRequest request, Set<String> currentStepFields) {

        if(Tools.isEmpty(formName)) throw new IllegalArgumentException("Form name must be provided to FormConditionsHandler.");
        this.formName = formName;
        this.request = request;
        this.currentStepFields = currentStepFields;

        this.formItemsConditionsRepository = getConditionsRepository();

        this.formItemsRepository = Tools.getSpringBean("formItemsRepository", FormItemsRepository.class);
        if(this.formItemsRepository == null) throw new IllegalStateException("FormConditionsHandler was not able to obtain FormItemsRepository");
    }


    /**
     * Check if a field should be hidden based on its visibility conditions.
     * Evaluates conditions against both session data (previous steps) and received data (current step).
     * Field is hidden when conditions are NOT met (inverse logic).
     *
     * @param stepItem the form item with potential visibility conditions
     * @param received the current step's submitted JSON data
     * @return true if the field should be hidden (conditions NOT met), false if visible
     */
    @Nullable
    protected Boolean isFieldHiddenByCondition(FormItemEntity stepItem, JSONObject received) {
        Boolean result = evaluateFieldConditions(stepItem, received, ConditionType.VISIBILITY);
        return result == null ? null : !result;
    }

    /**
     * Check if a field should be required based on its REQUIREMENT conditions.
     * Evaluates conditions against both session data (previous steps) and received data (current step).
     * Field is required when conditions are met (direct logic).
     *
     * @param stepItem the form item with potential requirement conditions
     * @param received the current step's submitted JSON data
     * @return true if the field should be required (all conditions met), false otherwise
     */
    @Nullable
    protected Boolean isFieldRequiredByCondition(FormItemEntity stepItem, JSONObject received) {
        return evaluateFieldConditions(stepItem, received, ConditionType.REQUIREMENT);
    }

    /**
     * Evaluates if all conditions are met for a field.
     * Returns whether the overall condition result is true (all individual conditions are met).
     *
     * @param stepItem the form item with conditions
     * @param received the current step's submitted JSON data
     * @param conditionType the type of conditions to evaluate (VISIBILITY or REQUIREMENT)
     * @return true if all conditions are met, false if not met, null if no conditions found
     */
    @Nullable
    private Boolean evaluateFieldConditions(FormItemEntity stepItem, JSONObject received, ConditionType conditionType) {
        List<FormItemsConditionEntity> conditions = getConditions(stepItem, conditionType);

        if (conditions == null || conditions.isEmpty()) return null; // no conditions found

        try {
            Boolean combinedResult = null;
            JoinOperatorType prevJoinOperator = JoinOperatorType.AND;
            String sessionPrefix = MultistepFormsService.getSessionKey(formName, request) + "_";

            for (FormItemsConditionEntity condition : conditions) {
                String fieldId = condition.getItemFormId();
                if (Tools.isEmpty(fieldId)) continue;

                OperatorType operatorType = condition.getOperator();
                String requiredValue = condition.getValue();
                boolean caseInsensitive = Boolean.TRUE.equals(condition.getCaseInsensitive());

                // First check current step data (received JSON), then previous steps from session.
                String actualValue = currentStepFields == null || currentStepFields.contains(fieldId)
                    ? getSubmittedConditionValue(received, fieldId) : null;
                if (actualValue == null) {
                    actualValue = getSessionValue(fieldId, sessionPrefix);
                }

                boolean met = evaluateOperator(operatorType, actualValue, requiredValue, caseInsensitive);
                if (combinedResult == null) {
                    combinedResult = met;
                } else {
                    if (prevJoinOperator == JoinOperatorType.OR) {
                        combinedResult = combinedResult || met;
                    } else {
                        combinedResult = combinedResult && met;
                    }
                }

                JoinOperatorType joinOperator = condition.getJoinOperatorType();
                prevJoinOperator = joinOperator != null ? joinOperator : JoinOperatorType.AND;
            }

            boolean allMet = combinedResult != null ? combinedResult : true;
            return allMet;
        } catch (Exception e) {
            Logger.debug(MultistepFormsService.class, "Failed to evaluate " + conditionType.name() + " condition for " + stepItem.getItemFormId() + ": " + e.getMessage());
            return false;
        }
    }

    private List<FormItemsConditionEntity> getConditions(FormItemEntity stepItem, ConditionType conditionType) {
        Integer domainId = CloudToolsForCore.getDomainId();
        String cacheKey = getConditionsCacheKey(stepItem.getId(), conditionType, domainId);
        if (validationConditions.containsKey(cacheKey)) return validationConditions.get(cacheKey);

        @SuppressWarnings("unchecked")
        List<FormItemsConditionEntity> conditions = (List<FormItemsConditionEntity>) Cache.getInstance().getObject(cacheKey);

        if (conditions == null) {
            conditions = formItemsConditionsRepository.findAllByFormItemIdAndConditionTypeAndDomainIdOrderBySortPriorityAsc(stepItem.getId(), conditionType, domainId);
            Cache.getInstance().setObject(cacheKey, new ArrayList<>(conditions), CACHE_MINUTES);
        }

        // A confirmation describes the rules actually evaluated, even if the shared cache changes mid-request.
        List<FormItemsConditionEntity> snapshot = new ArrayList<>();
        for (FormItemsConditionEntity condition : conditions) {
            FormItemsConditionEntity copy = new FormItemsConditionEntity();
            copy.setItemFormId(condition.getItemFormId());
            copy.setOperator(condition.getOperator());
            copy.setValue(condition.getValue());
            copy.setCaseInsensitive(condition.getCaseInsensitive());
            copy.setJoinOperatorType(condition.getJoinOperatorType());
            snapshot.add(copy);
        }
        validationConditions.put(cacheKey, snapshot);
        return snapshot;
    }

    /** Binds a step confirmation to the current condition definitions, without reusing CAPTCHA. */
    String getValidationRules(List<FormItemEntity> items) {
        JSONArray rules = new JSONArray();
        for (FormItemEntity item : items) {
            for (ConditionType type : ConditionType.values()) {
                JSONArray conditions = new JSONArray();
                for (FormItemsConditionEntity condition : getConditions(item, type)) {
                    conditions.put(new JSONArray().put(condition.getItemFormId()).put(condition.getOperator())
                        .put(condition.getValue()).put(condition.getCaseInsensitive()).put(condition.getJoinOperatorType()));
                }
                rules.put(new JSONArray().put(item.getId()).put(type).put(conditions));
            }
        }
        return rules.toString();
    }

    /** Compare submitted selections in the same comma-separated form used for confirmed answers. */
    private static String getSubmittedConditionValue(JSONObject received, String fieldId) {
        if (received.optJSONArray(fieldId) != null) {
            try {
                return Tools.join(MultistepFormsService.asArray(fieldId, received), ",");
            } catch (JSONException ignored) {
                // Preserve the comparison for malformed input; field validation reports the invalid selection.
            }
        }
        return received.optString(fieldId, null);
    }

    /** Reads a saved answer from the HTTP session, returning an empty string if it is missing. */
    private String getSessionValue(String fieldId, String sessionPrefix) {
        Object value = request.getSession().getAttribute(sessionPrefix + fieldId);
        String answer = value == null ? "" : value.toString();
        sessionDependencies.put(fieldId, answer);
        return answer;
    }

    /**
     * Evaluate a single condition operator.
     * @param operator the operator (equals, not_equals, contains, not_contains, empty, not_empty)
     * @param actualValue the actual field value
     * @param requiredValue the expected/required value
     * @return true if the condition is met
     */
    static boolean evaluateOperator(OperatorType operator, String actualValue, String requiredValue) {
        return evaluateOperator(operator, actualValue, requiredValue, false);
    }

    /**
     * Evaluate a single condition operator with optional case-insensitive comparison.
     * @param operator the operator (equals, not_equals, contains, not_contains, empty, not_empty)
     * @param actualValue the actual field value
     * @param requiredValue the expected/required value
     * @param caseInsensitive true if textual comparison should ignore case
     * @return true if the condition is met
     */
    static boolean evaluateOperator(OperatorType operator, String actualValue, String requiredValue, boolean caseInsensitive) {
        if (actualValue == null) actualValue = "";
        if (requiredValue == null) requiredValue = "";
        if (operator == null) operator = OperatorType.EQUALS;

        if (caseInsensitive) {
            actualValue = actualValue.toLowerCase(Locale.ROOT);
            requiredValue = requiredValue.toLowerCase(Locale.ROOT);
        }

        boolean hasActualValue = Tools.isNotEmpty(actualValue);

        switch (operator) {
            case NOT_EQUALS:
                return actualValue.equals(requiredValue) == false;
            case CONTAINS:
                return hasActualValue && actualValue.contains(requiredValue);
            case NOT_CONTAINS:
                return hasActualValue == false || actualValue.contains(requiredValue) == false;
            case STARTS_WITH:
                return hasActualValue && actualValue.startsWith(requiredValue);
            case ENDS_WITH:
                return hasActualValue && actualValue.endsWith(requiredValue);
            case EMPTY:
                return hasActualValue == false;
            case NOT_EMPTY:
                return hasActualValue;
            case EQUALS:
            default:
                return actualValue.equals(requiredValue);
        }
    }

    /**
     * Builds a map of visibility conditions for all items in a step.
     * Individual radios share a field name, so their keys include the zero-based option index.
     *
     * @param stepId ID of the step
     * @return conditions and initial hidden state keyed by itemFormId or itemFormId:index for individual radios
     */
    public final JSONObject getVisibilityConditions(Long stepId) {
        return getConditionalMap(stepId, ConditionType.VISIBILITY, "hidden", false, "visibility");
    }

    /**
     * Build a JSON map of requirement conditions for the given step.
     * Structure mirrors getVisibilityConditions: keys are itemFormId, values contain
     * "conditions" array and "required" boolean (true when cross-step conditions are all met).
     *
     * @param stepId ID of the step
     * @return JSONObject where keys are itemFormId and values are objects with "conditions" array and "required" boolean
     */
    public final JSONObject getRequirementConditions(Long stepId) {
        return getConditionalMap(stepId, ConditionType.REQUIREMENT, "required", true, "requirement");
    }

    private JSONObject getConditionalMap(Long stepId, ConditionType conditionType, String resultKey, boolean resultWhenAllMet, String conditionLabel) {

        JSONObject result = new JSONObject();
        Integer domainId = CloudToolsForCore.getDomainId();
        String sessionPrefix = MultistepFormsService.getSessionKey(formName, request) + "_";

        List<FormItemEntity> stepItems = formItemsRepository.getAllStepItems(stepId, domainId);
        Set<String> currentStepFieldIds = new HashSet<>();
        List<Long> stepItemIds = new ArrayList<>();
        for (FormItemEntity stepItem : stepItems) {
            if (Tools.isNotEmpty(stepItem.getItemFormId())) currentStepFieldIds.add(stepItem.getItemFormId());
            if (stepItem.getId() != null) stepItemIds.add(stepItem.getId());
        }

        Map<Long, List<FormItemsConditionEntity>> conditionsByItemId = new HashMap<>();
        if (stepItemIds.isEmpty() == false) {
            List<FormItemsConditionEntity> allStepConditions = formItemsConditionsRepository.findAllByFormItemIdInAndDomainIdOrderByFormItemIdAscSortPriorityAsc(stepItemIds, domainId);
            for (FormItemsConditionEntity condition : allStepConditions) {
                if (conditionType.equals(condition.getConditionType()) == false) continue;
                conditionsByItemId.computeIfAbsent(condition.getFormItemId(), key -> new ArrayList<>()).add(condition);
            }
        }

        Map<String, Integer> radioCounts = new HashMap<>();
        for (FormItemEntity stepItem : stepItems) {
            String target = stepItem.getItemFormId();
            if (conditionType == ConditionType.VISIBILITY && "radio".equals(stepItem.getFieldType())) {
                // Count every rendered option, including those without a condition.
                int index = radioCounts.merge(target, 1, Integer::sum) - 1;
                target += ":" + index;
            }
            List<FormItemsConditionEntity> conditionsX = conditionsByItemId.get(stepItem.getId());
            if (conditionsX == null || conditionsX.isEmpty()) continue;

            JSONArray conditions = new JSONArray();
            for (FormItemsConditionEntity condition : conditionsX) {
                JSONObject cond = new JSONObject();
                cond.put("fieldId", condition.getItemFormId());
                cond.put("operator", condition.getOperator().getValue());
                cond.put("value", condition.getValue());
                cond.put("caseInsensitive", Boolean.TRUE.equals(condition.getCaseInsensitive()));
                if (condition.getJoinOperatorType() != null) {
                    cond.put("joinOperator", condition.getJoinOperatorType().name());
                }
                conditions.put(cond);
            }

            boolean conditionResult = false;
            try {

                boolean allFromPreviousSteps = true;
                Boolean combinedResult = null;

                for (int i = 0; i < conditions.length(); i++) {
                    JSONObject cond = conditions.getJSONObject(i);
                    String fieldId = cond.optString("fieldId", "");
                    OperatorType operatorType = OperatorType.fromString(cond.optString("operator", "equals"));
                    String requiredValue = cond.optString("value", "");
                    boolean caseInsensitive = cond.optBoolean("caseInsensitive", false);

                    if (Tools.isEmpty(fieldId)) continue;

                    if (currentStepFieldIds.contains(fieldId)) {
                        allFromPreviousSteps = false;
                        continue;
                    }

                    String storedValue = getSessionValue(fieldId, sessionPrefix);

                    boolean met = evaluateOperator(operatorType, storedValue, requiredValue, caseInsensitive);

                    if (combinedResult == null) {
                        combinedResult = met;
                    } else {
                        // Use joinOperator from the PREVIOUS condition (postfix operator)
                        JSONObject prevCond = conditions.getJSONObject(i - 1);
                        String joinOp = prevCond.optString("joinOperator", "AND");
                        if ("OR".equalsIgnoreCase(joinOp)) {
                            combinedResult = combinedResult || met;
                        } else {
                            combinedResult = combinedResult && met;
                        }
                    }
                }

                boolean allMet = combinedResult != null ? combinedResult : true;
                conditionResult = allFromPreviousSteps && (resultWhenAllMet ? allMet : !allMet);
            } catch (Exception e) {
                Logger.debug(FormHtmlHandler.class, "Failed to evaluate " + conditionLabel + " condition for item " + stepItem.getItemFormId() + ": " + e.getMessage());
            }

            JSONObject entry = new JSONObject();
            entry.put("conditions", conditions);
            entry.put(resultKey, conditionResult);
            result.put(target, entry);
        }

        return result;
    }
}
