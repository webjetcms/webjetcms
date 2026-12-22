package sk.iway.iwcm.components.ai.rest;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.webjetcms.ai.AiErrorCategory;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.UploadFileTools;
import sk.iway.iwcm.components.ai.dto.AssistantResponseDTO;
import sk.iway.iwcm.components.ai.dto.InputDataDTO;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionRepository;
import sk.iway.iwcm.components.ai.providers.ProviderCallException;
import sk.iway.iwcm.components.ai.stat.jpa.AiStatRepository;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.system.datatable.json.DataTableAi;
import sk.iway.iwcm.system.datatable.json.DataTableColumn;

/**
 * REST controller for AI assistants - handles XHR requests from UI
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/rest/ai/assistant/")
@PreAuthorize("@WebjetSecurityService.hasPermission('cmp_ai_button')")
public class AssistantController extends AiChatRequestSupport {

    private final AiService aiService;
    private final AiStatRepository statRepo;
    private final AssistantDefinitionRepository assistantRepo;

    private final AiTaskRegistry aiTaskRegistry;

    @PostMapping(value = "/response/", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AssistantResponseDTO getAiReponse(@RequestBody InputDataDTO inputData, HttpServletRequest request) {
        return runAssistant(inputData, true, "AI response error: ",
            () -> aiService.getAiResponse(inputData, statRepo, assistantRepo, request));
    }

    /** Runs a page chat turn with validated files that are not saved to chat history. */
    @PostMapping(value = "/response/", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AssistantResponseDTO uploadResponse(@RequestParam String message, @RequestParam("files") List<MultipartFile> files,
        HttpServletRequest request) {
        return getAiReponse(uploadInput(message, files), request);
    }

    @PostMapping(value = "/response-image/", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AssistantResponseDTO getAiImageReponse(@RequestBody InputDataDTO inputData, HttpServletRequest request) {
        return runAssistant(inputData, false, "AI response image error: ",
            () -> aiService.getAiImageResponse(inputData, statRepo, assistantRepo, request));
    }

    @PostMapping(value="/response-stream/", consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = { MediaType.TEXT_PLAIN_VALUE, MediaType.APPLICATION_NDJSON_VALUE })
    public void streamData(@RequestBody InputDataDTO inputData, HttpServletRequest request, HttpServletResponse response) throws IOException {
        // Older clients keep the plain-text format; the admin UI explicitly requests framed messages.
        boolean framed = MediaType.parseMediaTypes(request.getHeader("Accept")).stream()
            .anyMatch(type -> MediaType.APPLICATION_NDJSON.includes(type) && type.getQualityValue() > 0);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType((framed ? MediaType.APPLICATION_NDJSON_VALUE : MediaType.TEXT_PLAIN_VALUE)
            + ";charset=" + StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no"); // for Nginx (disable buffering)

        OutputStreamWriter output = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8);
        AssistantStreamWriter streamWriter = framed ? new AssistantStreamWriter(output) : null;
        try (BufferedWriter writer = new BufferedWriter(framed ? streamWriter : output)) {
            // Commit the authorized response before provider work moves to a worker.
            writer.flush();
            AssistantResponseDTO responseDto = runAssistant(inputData, true, "AI streamed response error: ",
                () -> aiService.getAiStreamResponse(inputData, statRepo, assistantRepo, writer, request));
            if (streamWriter != null) {
                writer.flush();
                streamWriter.writeResult(responseDto);
            } else {
                writer.write(responseDto.toJsonString());
            }
        }
    }

    /** Streams a page chat turn using the same upload validation and cancellation as ordinary turns. */
    @PostMapping(value = "/response-stream/", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
        produces = { MediaType.TEXT_PLAIN_VALUE, MediaType.APPLICATION_NDJSON_VALUE })
    public void uploadStream(@RequestParam String message, @RequestParam("files") List<MultipartFile> files,
        HttpServletRequest request, HttpServletResponse response) throws IOException {
        streamData(uploadInput(message, files), request, response);
    }

    private InputDataDTO uploadInput(String message, List<MultipartFile> files) {
        InputDataDTO input = readMessage(message, InputDataDTO.class);
        if (input == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalidInput");
        input.setChatAttachments(AiChatAttachments.read(files));
        return input;
    }

    public ResponseEntity<Map<String, String>> uploadError(ResponseStatusException exception) {
        return error(exception);
    }

    @GetMapping("/file/binary/")
	public void execute(@RequestParam String fileName, HttpServletRequest request, HttpServletResponse response) {
        try {
            AiTempFileStorage.downloadFile(fileName, request, response);
        } catch (IOException e) {
            if (response.isCommitted() == false) response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        } catch(Exception e) {
            sk.iway.iwcm.Logger.error(e);
            if (response.isCommitted() == false) response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/save-temp-file/")
    public AssistantResponseDTO saveTempFile(@RequestParam("tempFileName") String tempFileName, @RequestParam("imageName") String imageName, @RequestParam("imageLocation") String imageLocation, HttpServletRequest request) throws IOException {
        AssistantResponseDTO response = new AssistantResponseDTO();
        try {
            String result = AiTempFileStorage.saveTempFile(tempFileName, imageName, imageLocation, request);
            response.setResponse(result);
        } catch (Exception e) {
            response.setError(e.getMessage());
        }
        return response;
    }

    @GetMapping(value = "/bonus-content/", produces = "text/plain; charset=UTF-8")
    public String getBonusContent(@RequestParam("assistantId") Long assistantId, HttpServletRequest request, HttpServletResponse response) {
        return aiService.getBonusHtml(assistantId, assistantRepo, request);
    }

    @PostMapping("/new-image-location/")
    public String getNewImageLocation(@RequestParam("docId") Integer docId, @RequestParam("groupId") Integer groupId, @RequestParam("title") String title) {
        return UploadFileTools.getPageUploadSubDir(docId, groupId, title, "/images");
    }

    private AssistantResponseDTO runAssistant(InputDataDTO input, boolean interactive, String auditMessage, Callable<AssistantResponseDTO> call) {
        try {
            input.setBonusParams(null); // Only server-side callers can supply extra prompt parameters.
            input.getExecution().setInteractiveAssistant(interactive);
            AssistantResponseDTO result = call.call();
            return result == null ? AssistantResponseDTO.fromError(null) : result;
        } catch (Exception exception) {
            AssistantResponseDTO response = AssistantResponseDTO.fromError(exception);
            if (!AiErrorCategory.CANCELLED.name().equals(response.getErrorCategory())) {
                exception.printStackTrace();
                if (!(exception instanceof ProviderCallException)) {
                    Adminlog.add(Adminlog.TYPE_AI, auditMessage + response.getError(), 0L, -1L);
                }
            }
            return response;
        }
    }

    @GetMapping("/check-name-location/")
    public AssistantResponseDTO checkFileNamesLocationCombo(@RequestParam("fileLocation") String fileLocation, @RequestParam("currentName") String currentName, @RequestParam("generatedName") String generatedName) {
        AssistantResponseDTO response = new AssistantResponseDTO();
        try {
            response.setResponse( aiService.checkExistance(fileLocation, currentName, generatedName) );
        } catch (IOException ex) {
            response.setError( ex.getMessage() );
        }
        return response;
    }

    @PostMapping("/other-button-column/")
    public DataTableColumn getOtherButtonData(@RequestParam String fieldName, @RequestParam String javaClassName, @RequestParam(required = false) String renderFormat, HttpServletRequest request) {
        //create fake DatatableColumn for passing to service
        DataTableColumn column = new DataTableColumn();
        column.setName(fieldName);
        if (Tools.isNotEmpty(renderFormat)) column.setRenderFormat(renderFormat);

        List<DataTableAi> ai = AiService.getAiAssistantsForField(fieldName, javaClassName, column, sk.iway.iwcm.i18n.Prop.getInstance(request));
        column.setAi(ai); //set also to column for future use

        return column;
    }

    /** Returns configured assistants explicitly bound to global chat in the current domain. */
    @GetMapping("/chat-assistants/")
    public List<DataTableAi> getChatAssistants(HttpServletRequest request) {
        return aiService.getChatAssistants(assistantRepo, sk.iway.iwcm.i18n.Prop.getInstance(request));
    }

    /** Lists the skills and tools available in the active assistant's chat composer. */
    @GetMapping("/references/")
    public AiToolService.ChatReferences references(@RequestParam long assistantId, HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return aiService.chatReferences(assistantId, request);
    }

    /** Returns current tool permissions and browser instructions immediately before an assistant runs. */
    @GetMapping("/runtime/")
    public AiToolService.RuntimeMetadata runtime(@RequestParam long assistantId, HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return aiService.runtimeMetadata(assistantId, request);
    }

    @GetMapping(value = "/stop-assistant/")
    public boolean stopAssistant(@RequestParam("assistantId") Long assistantId, @RequestParam("timestamp") Long timestamp, HttpServletRequest request) {
        return aiTaskRegistry.cancel(assistantId, timestamp, request);
    }
}
