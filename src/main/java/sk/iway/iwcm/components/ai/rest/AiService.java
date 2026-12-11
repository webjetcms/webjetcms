package sk.iway.iwcm.components.ai.rest;

import static sk.iway.iwcm.components.ai.jpa.SupportedActions.doesSupportAction;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.ai.dto.AssistantResponseDTO;
import sk.iway.iwcm.components.ai.dto.InputDataDTO;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionRepository;
import sk.iway.iwcm.components.ai.jpa.SupportedActions;
import sk.iway.iwcm.components.ai.providers.AiInterface;
import sk.iway.iwcm.components.ai.providers.LibrarySupportLogic;
import sk.iway.iwcm.components.ai.providers.ProviderCallException;
import sk.iway.iwcm.components.ai.providers.WebjetAiConfigurationService;
import sk.iway.iwcm.components.ai.stat.jpa.AiStatRepository;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.OptionDto;
import sk.iway.iwcm.system.datatable.json.DataTableAi;
import sk.iway.iwcm.system.datatable.json.DataTableColumn;
import sk.iway.iwcm.system.datatable.json.LabelValue;

/**
 * Main service for AI assistants - handles calls to specific providers
 */
@Service
public class AiService {

    private final List<AiInterface> aiInterfaces;
    private final AiTaskRegistry aiTaskRegistry;
    private final WebjetAiConfigurationService configurationService;
    @Autowired
    private AiToolService tools;

    private static final String CACHE_OPTION_KEYS = "AiService.ProviderOptions.";
    private static final int CACHE_MODELS_TIME = 24 * 60;
    private static final String GROUPS_PREFIX = "components.ai_assistants.groups.";

    private static final Comparator<AssistantDefinitionEntity> ASSISTANT_ORDER =
        Comparator.comparing(AssistantDefinitionEntity::getGroupName, Comparator.nullsFirst(String::compareTo))
            .thenComparing(AssistantDefinitionEntity::getName);

    @Autowired
    public AiService(
        List<AiInterface> aiInterfaces,
        AiTaskRegistry aiTaskRegistry,
        WebjetAiConfigurationService configurationService
    ) {
        this.aiInterfaces = aiInterfaces;
        this.aiTaskRegistry = aiTaskRegistry;
        this.configurationService = configurationService;
    }

    /* PUBLIC METHODS */
    public List<LabelValue> getProviders(Prop prop) {
        List<LabelValue> supportedValues = new ArrayList<>();
        for(AiInterface aiInterface : aiInterfaces) {
            String configuredAppend = "";
            if (aiInterface.isInit() == false) configuredAppend = " (" + prop.getText("components.ai_assistants.provider.not_configured") + ")";
            supportedValues.add( new LabelValue(prop.getText(aiInterface.getTitleKey()) + configuredAppend, aiInterface.getProviderId()) );
        }
        return supportedValues;
    }

    public List<LabelValue> getModelOptions(String provider, Prop prop, HttpServletRequest request) {
        AiInterface providerInterface = providers(provider).findFirst().orElse(null);
        if (providerInterface == null || !providerInterface.isInit()) return new ArrayList<>();

        String cacheKey = CACHE_OPTION_KEYS + provider + "."
            + configurationService.modelCacheDiscriminator(providerInterface, request);

        try {
            Cache c = Cache.getInstance();
            @SuppressWarnings("unchecked")
            List<LabelValue> cachedModels = (List<LabelValue>)c.getObject(cacheKey);
            if(cachedModels != null) return cachedModels;
        } catch (Exception e) {
            return new ArrayList<>();
        }

        List<LabelValue> supportedValues = providerInterface.getSupportedModels(prop, request);
        if (supportedValues.isEmpty()) return supportedValues;

        try {
            Cache c = Cache.getInstance();
            c.setObject(cacheKey, supportedValues, CACHE_MODELS_TIME);
        } catch (Exception e) {
            e.printStackTrace();
        }

        return supportedValues;
    }

    public List<String> getModelOptions(String term, String provider, Prop prop, HttpServletRequest request) {
        List<String> values = new ArrayList<>();
        if (Tools.isEmpty(provider)) return values;
        for (LabelValue label : getModelOptions(provider, prop, request)) {
            String value = label.getValue();
            if ("%".equals(term) || value.toLowerCase().contains(term.toLowerCase())) values.add(value);
        }
        return values;
    }

    public AssistantResponseDTO getAiResponse(InputDataDTO inputData, AiStatRepository statRepo, AssistantDefinitionRepository assistantRepo, HttpServletRequest request) throws IllegalStateException, ProviderCallException {
        return textResponse(inputData, statRepo, assistantRepo, null, request);
    }

    public AssistantResponseDTO getAiImageResponse(InputDataDTO inputData, AiStatRepository statRepo, AssistantDefinitionRepository assistantRepo, HttpServletRequest request) throws IllegalStateException, ProviderCallException {

        Prop prop = Prop.getInstance(request);
        inputData.prepareData(request);

        AssistantDefinitionEntity assistant = getAssistant(inputData.getAssistantId(), assistantRepo, prop);

        if (!doesSupportAction(assistant, SupportedActions.GENERATE_IMAGE, SupportedActions.EDIT_IMAGE)) {
            throw new IllegalStateException( getNotSupportedAction(prop) );
        }
        checkTokenLimit(assistant.getId(), assistantRepo, prop);

        AiInterface provider = requireConfiguredProvider(assistant, prop);
        return aiTaskRegistry.runAssistantTask(() -> provider.getAiImageResponse(assistant, inputData, prop, statRepo, request), inputData, request);
    }

    public AssistantResponseDTO getAiStreamResponse(InputDataDTO inputData, AiStatRepository statRepo, AssistantDefinitionRepository assistantRepo, BufferedWriter writer, HttpServletRequest request) throws IllegalStateException, ProviderCallException {
        return textResponse(inputData, statRepo, assistantRepo, writer, request);
    }

    /** Prepares text input once for both transports, then dispatches through the cancellable task registry. */
    private AssistantResponseDTO textResponse(InputDataDTO inputData, AiStatRepository statRepo,
        AssistantDefinitionRepository assistantRepo, BufferedWriter writer, HttpServletRequest request) throws ProviderCallException {
        Prop prop = Prop.getInstance(request);
        inputData.prepareData(request);

        AssistantDefinitionEntity stored = getAssistant(inputData.getAssistantId(), assistantRepo, prop);
        if(doesSupportAction(stored, SupportedActions.GENERATE_TEXT, SupportedActions.LIVE_CHAT) == false) {
            throw new IllegalStateException( getNotSupportedAction(prop) );
        }
        var runtime = inputData.getExecution().isInteractiveAssistant()
            ? tools.resolve(stored, CloudToolsForCore.getDomainId(), request)
            : tools.resolveForBackend(stored, CloudToolsForCore.getDomainId(), request);
        AssistantDefinitionEntity assistant = runtime.assistant();
        checkTokenLimit(assistant.getId(), assistantRepo, prop);
        validateChatAttachments(assistant, inputData, prop);

        if(shouldRemoveHtml(assistant, inputData)) {
            inputData.removeHtml();
        }

        AiInterface provider = requireConfiguredProvider(assistant, prop);
        if (inputData.getExecution().isInteractiveAssistant()) {
            var groups = tools.referencedGroups(runtime, inputData.getUserPrompt());
            inputData.getExecution().setToolProtocol(SupportedActions.LIVE_CHAT.getAction().equals(stored.getAction())
                ? AiToolProtocol.prepareForChat(runtime, inputData.getToolResults(), stored.getInstructions(), groups)
                : AiToolProtocol.prepare(runtime, inputData.getToolResults(), stored.getInstructions(), groups));
            if (inputData.getExecution().getToolProtocol() != null && !(provider instanceof LibrarySupportLogic)) {
                throw new IllegalArgumentException("This provider adapter cannot run assistant tools.");
            }
        }
        if (writer != null && !provider.isStreamingEnabled(assistant)) throw new IllegalStateException(getNotSupportedAction(prop));
        return aiTaskRegistry.runAssistantTask(() -> writer == null
            ? provider.getAiResponse(assistant, inputData, prop, statRepo, request)
            : provider.getAiStreamResponse(assistant, inputData, prop, statRepo, writer, request), inputData, request);
    }

    private Stream<AiInterface> providers(String id) {
        return aiInterfaces.stream().filter(provider -> provider.getProviderId().equals(id));
    }

    private Optional<AiInterface> configuredProvider(AssistantDefinitionEntity assistant) {
        return providers(assistant.getProvider()).filter(AiInterface::isInit).findFirst();
    }

    private AiInterface requireConfiguredProvider(AssistantDefinitionEntity assistant, Prop prop) {
        return configuredProvider(assistant).orElseThrow(() -> new IllegalStateException(prop.getText("html_area.insert_image.error_occured")));
    }

    static boolean shouldRemoveHtml(AssistantDefinitionEntity assistant, InputDataDTO inputData) {
        return Tools.isFalse(assistant.getKeepHtml()) && inputData.isStructuredInput() == false;
    }

    /** CMS providers enabled for uploads and history. Saved chat also requires model continuation support. */
    static boolean supportsChatFilesAndHistory(AssistantDefinitionEntity assistant) {
        return "openai".equals(assistant.getProvider()) || "gemini".equals(assistant.getProvider());
    }

    /** Restricts multipart input to supported text chat assistants before starting provider work. */
    static void validateChatAttachments(AssistantDefinitionEntity assistant, InputDataDTO inputData, Prop prop) {
        if (inputData.getChatAttachments() == null || inputData.getChatAttachments().isEmpty()) return;
        if (!SupportedActions.LIVE_CHAT.getAction().equals(assistant.getAction())
            || !supportsChatFilesAndHistory(assistant)
            || !InputDataDTO.InputValueType.TEXT.equals(inputData.getInputValueType())) {
            throw new IllegalStateException(prop.getText("components.ai_assistants.chat.attachmentsUnavailable.js"));
        }
    }

    private boolean isStreamingEnabled(AssistantDefinitionEntity assistant) {
        return providers(assistant.getProvider()).findFirst().map(provider -> provider.isStreamingEnabled(assistant)).orElse(false);
    }

    private boolean isPersistentChatEnabled(AssistantDefinitionEntity assistant) {
        return supportsChatFilesAndHistory(assistant) && providers(assistant.getProvider())
            .anyMatch(provider -> provider instanceof LibrarySupportLogic library && library.supportsPersistentChat(assistant));
    }

    public String getBonusHtml(Long assistantId, AssistantDefinitionRepository assistantRepo, HttpServletRequest request) {

        Prop prop = Prop.getInstance(request);
        AssistantDefinitionEntity assistant = getAssistant(assistantId, assistantRepo, prop);
        String bonusHtml = configuredProvider(assistant).map(provider -> provider.getBonusHtml(assistant, prop)).orElse(null);
        if (Tools.isNotEmpty(bonusHtml)) return bonusHtml;

        //for chat fields enable option to add content after current OR replace it
        if (Tools.isTrue(assistant.getUserPromptEnabled()) && assistant.getAction().equals(SupportedActions.LIVE_CHAT.getAction())) {
            String editHTML = "";
            String checked = " checked";
            if (Tools.isNotEmpty(assistant.getFieldFrom())) {
                editHTML = """
                    <input type="radio" class="btn-check" name="bonusContent-replaceMode" id="bonusContent-replaceMode-edit" value="edit" autocomplete="off" checked>
                    <label class="btn btn-outline-primary btn-sm" for="bonusContent-replaceMode-edit" title="%s" data-bs-toggle="tooltip">%s</label>
                """.formatted(
                    prop.getText("components.ai_assistants.editor.replaceMode.edit.tooltip"),
                    prop.getText("components.ai_assistants.editor.replaceMode.edit")
                );
                checked = "";
            }

            return """
                <div class='bonus-content row mt-3'>
                    <div class='col-12'>
                        <div class="btn-group" role="group" aria-label="%s">
                            <input type="radio" class="btn-check" name="bonusContent-replaceMode" id="bonusContent-replaceMode-append" value="append" autocomplete="off" %s>
                            <label class="btn btn-outline-primary btn-sm" for="bonusContent-replaceMode-append" title="%s" data-bs-toggle="tooltip">%s</label>

                            %s

                            <input type="radio" class="btn-check" name="bonusContent-replaceMode" id="bonusContent-replaceMode-replace" value="replace" autocomplete="off">
                            <label class="btn btn-outline-primary btn-sm" for="bonusContent-replaceMode-replace" title="%s" data-bs-toggle="tooltip">%s</label>
                        </div>
                    </div>
                </div>
            """.formatted(
                prop.getText("components.ai_assistants.editor.replaceMode.label"),
                checked,
                prop.getText("components.ai_assistants.editor.replaceMode.append.tooltip"),
                prop.getText("components.ai_assistants.editor.replaceMode.append"),
                editHTML,
                prop.getText("components.ai_assistants.editor.replaceMode.replace.tooltip"),
                prop.getText("components.ai_assistants.editor.replaceMode.replace")
            );
        }

        return null;
    }

    private AssistantDefinitionEntity getAssistant(Long assistantId, AssistantDefinitionRepository assistantRepo, Prop prop) {
        if(assistantId == null || assistantId < 1L) throw new IllegalStateException( getNotFoundAssistantErr(prop) );
        Optional<AssistantDefinitionEntity> assistant = assistantRepo.findByIdAndDomainId(assistantId, CloudToolsForCore.getDomainId());
        if(assistant.isPresent() == false) throw new IllegalStateException( getNotFoundAssistantErr(prop) );
        return assistant.get();
    }

    public List<OptionDto> getGroupsOptions(Prop prop) {
        //group is defined as text key with prefix
        Map<String,String> groups = prop.getTextStartingWith(GROUPS_PREFIX);

        //sort groups by key
        List<OptionDto> groupsList = new ArrayList<>();
        for (Map.Entry<String, String> entry : groups.entrySet()) {
            //skip empty/- values - so the user can aka delete default entries
            if (Tools.isEmpty(entry.getValue()) || entry.getValue().length()<2) continue;
            groupsList.add(new OptionDto(entry.getValue(), entry.getKey().substring(GROUPS_PREFIX.length()), null));
        }
        groupsList.sort(Comparator.comparing(OptionDto::getValue));
        return groupsList;
    }

    /* PRIVATE SUPPORT METHODS */

    /**
     * Rejects scheduling when the assistant's current database usage has reached its limit.
     *
     * @param assistantId assistant to check
     * @param assistantRepo repository used to query the current token usage
     * @param prop translations for the current request
     * @throws IllegalStateException if the assistant has reached its token limit
     */
    private void checkTokenLimit(Long assistantId, AssistantDefinitionRepository assistantRepo, Prop prop) {
        if (assistantRepo.countWithReachedTokenLimit(assistantId, CloudToolsForCore.getDomainId()) > 0) {
            throw new IllegalStateException(prop.getText("components.ai_assistants.token_limit.reached.js"));
        }
    }

    private String getNotSupportedAction(Prop prop) {
        return prop.getText("components.ai_assistants.not_supproted_action_err");
    }

    private String getNotFoundAssistantErr(Prop prop) {
        return prop.getText("components.ai_assistants.not_found");
    }

    public String checkExistance(String fileLocation, String currentName, String generatedName) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        ArrayNode response = mapper.createArrayNode();

        if (Tools.isEmpty(fileLocation) == true) throw new IOException("XX");

        Path location = Paths.get(Tools.getRealPath(fileLocation));

        if (Files.notExists(location)) {
            //In this scenario ... location does not exist YET, so no re-write can happen
            putAnswer(response, currentName, false);
            putAnswer(response, generatedName, false);
            return response.toString();
        }

        if (Files.isDirectory(location) == false) throw new IOException("Location is not a dicrectory");

        putAnswer(response, currentName, containFileName(location, currentName));
        putAnswer(response, generatedName, containFileName(location, generatedName));

        return response.toString();
    }

    private void putAnswer(ArrayNode response, String name, boolean doExist) {
        ObjectNode newObject = response.addObject();
        newObject.put("name", name);
        newObject.put("doExist", doExist);
    }

    private boolean containFileName(Path location, String targetName) throws IOException {
        //compare only names without extension
        final String targetNameNoExt = FileTools.getFileNameWithoutExtension(targetName);
        try (var stream = Files.list(location)) {
            return stream
                .filter(Files::isRegularFile)
                .map(path -> path.getFileName().toString())
                .map(name -> {
                    int dotIndex = name.lastIndexOf('.');
                    return (dotIndex == -1) ? name : name.substring(0, dotIndex);
                })
                .anyMatch(baseName -> baseName.equalsIgnoreCase(targetNameNoExt));
        }
    }

    /**
     * Lists active assistants explicitly bound to global chat in the current domain with configured providers.
     * Source and target fields are omitted because the conversation has no page context.
     *
     * @param assistantRepo repository used by the domain-scoped assistant cache
     * @param prop current administration language
     * @return client metadata in the same group/name order as editor assistants
     */
    public List<DataTableAi> getChatAssistants(AssistantDefinitionRepository assistantRepo, Prop prop) {
        return AiAssistantsService.getAssistantsFromDB(assistantRepo).stream()
            .filter(AiAssistantsService::isGlobalChatAssistant)
            .filter(assistant -> Tools.isFalse(assistant.getActive()) == false)
            .filter(assistant -> configuredProvider(assistant).isPresent())
            .sorted(ASSISTANT_ORDER)
            .map(assistant -> toClientAssistant(assistant, prop, this))
            .toList();
    }

    public AiToolService.ChatReferences chatReferences(long assistantId, HttpServletRequest request) {
        return tools.chatReferences(assistantId, request, Prop.getInstance(request));
    }

    public AiToolService.RuntimeMetadata runtimeMetadata(long assistantId, HttpServletRequest request) {
        return tools.runtimeMetadata(assistantId, request);
    }

    private static DataTableAi toClientAssistant(AssistantDefinitionEntity assistant, Prop prop, AiService aiService) {
        DataTableAi ai = new DataTableAi();
        ai.setAssistantId(assistant.getId());
        ai.setDescription(assistant.getDisplayName(prop));
        ai.setProvider(assistant.getProvider());

        String providerTitleKey = "components.ai_assistants.provider." + assistant.getProvider() + ".title";
        String providerTitle = prop.getText(providerTitleKey);
        if (providerTitleKey.equals(providerTitle)) providerTitle = assistant.getProvider();
        ai.setProviderTitle(providerTitle);

        ai.setUseStreaming(aiService == null ? Tools.isTrue(assistant.getUseStreaming()) : aiService.isStreamingEnabled(assistant));
        ai.setPersistentChat(aiService != null && aiService.isPersistentChatEnabled(assistant));
        if ("generate_text".equals(assistant.getAction()) && !Tools.isTrue(assistant.getUserPromptEnabled())
                && aiService != null && aiService.tools != null
                && RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes context) {
            ai.setHasInstructionContext(aiService.tools.hasInstructionContext(assistant, context.getRequest()));
        }
        ai.setAction(assistant.getAction());
        ai.setGroupName(prop.getText(AssistantDefinitionRestController.GROUPS_PREFIX + assistant.getGroupName()));
        ai.setUserPromptEnabled(Tools.isTrue(assistant.getUserPromptEnabled()));
        ai.setUserPromptLabel(prop.getText(assistant.getUserPromptLabel()));
        ai.setIcon(assistant.getIcon());
        if (Tools.isEmpty(ai.getIcon())) ai.setIcon("clipboard-text");

        // Text and chat fetch the effective browser instructions immediately before execution.
        if ("browser".equals(ai.getProvider()) && !"generate_text".equals(ai.getAction()) && !"live_chat".equals(ai.getAction())) {
            ai.setInstructions(assistant.getInstructions());
        }
        return ai;
    }

    public static List<DataTableAi> getAiAssistantsForField(String toField, String javaClassName, DataTableColumn column, Prop prop) {
        List<DataTableAi> aiList = new ArrayList<>();
        try {
            List<AssistantDefinitionEntity> assistants = AiAssistantsService.getAssistantAndFieldFrom(toField, column, javaClassName);

            if (assistants.isEmpty()) return aiList;
            assistants.sort(ASSISTANT_ORDER);
            AiService aiService = Tools.getSpringBean("aiService", AiService.class);
            for (AssistantDefinitionEntity assistant : assistants) {
                DataTableAi ai = toClientAssistant(assistant, prop, aiService);
                ai.setFrom(assistant.getFieldFrom());
                ai.setTo(toField);
                ai.setToDefinition(assistant.getFieldTo());
                if (!ai.isEmpty()) aiList.add(ai);
            }

            if (AiAssistantsService.isCustomField(toField)) {
                List<DataTableAi> specific = new ArrayList<>();
                for (DataTableAi ai : aiList) {
                    boolean matches = Arrays.stream(Tools.getTokens(ai.getToDefinition(), "\n,;", true))
                        .anyMatch(binding -> !"*".equals(binding) && AiAssistantsService.isMatching(binding, toField));
                    if (matches) specific.add(ai);
                }
                if (!specific.isEmpty()) return specific;
            }
        } catch (Exception e) {
            Logger.error(DataTableAi.class, "Error setting properties", e);
        }
        return aiList;
    }
}
