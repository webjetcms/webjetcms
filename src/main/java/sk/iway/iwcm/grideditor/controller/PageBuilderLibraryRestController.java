package sk.iway.iwcm.grideditor.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.components.ai.tools.AiTool;
import sk.iway.iwcm.components.ai.tools.AiToolDescription;
import sk.iway.iwcm.grideditor.dto.BlockDto;
import sk.iway.iwcm.grideditor.dto.GroupDto;
import sk.iway.iwcm.grideditor.service.PageBuilderBlockRenderer;
import sk.iway.iwcm.grideditor.service.PageBuilderBlockRenderer.TextSlot;

/** Provides Website Builder and external editors with section blocks from the destination template's picker. */
@RestController
@RequestMapping(value = "/admin/rest/page-builder-library", produces = MediaType.APPLICATION_JSON_VALUE)
@PreAuthorize("@WebjetSecurityService.hasPermission('menuWebpages')")
@AiTool(description = "components.ai.tools.page_builder_library.context", include = {"list", "describe", "prepare"})
public class PageBuilderLibraryRestController {
    private static final int PAGE_SIZE = 30;
    private final GridEditorController picker;

    public PageBuilderLibraryRestController(GridEditorController picker) {
        this.picker = picker;
    }

    public record Card(String id, String type, String group, String title, List<String> tags, String preview) {
        boolean matches(String term) {
            return (group + " " + title + " " + String.join(" ", tags)).toLowerCase(Locale.ROOT).contains(term);
        }
    }

    public record BlockPage(int templateGroupId, List<Card> blocks, boolean hasMore) {}
    public record Description(String id, List<TextSlot> slots) {}
    public record Selection(@NotBlank String id, Map<String, String> texts) {}
    public record Composition(@NotEmpty @Size(max = 32) List<@NotNull @Valid Selection> blocks) {}
    public record Prepared(String html) {}
    private record LibraryBlock(String pickerId, Card card, String html) {}

    /** Lists design metadata without sending the library HTML to the caller. */
    @GetMapping("/list")
    public BlockPage list(@RequestParam(required = false) Integer groupId, @RequestParam(required = false) Integer docId,
            @RequestParam(required = false) Integer tempId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "") String search, HttpServletRequest request) {
        PageBuilderLibraryTarget target = PageBuilderLibraryTarget.resolve(groupId, docId, tempId, request);
        if (page < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be zero or greater.");
        String term = search.strip().toLowerCase(Locale.ROOT);
        List<Card> cards = read(target, Set.of()).stream().map(LibraryBlock::card)
                .filter(card -> card.matches(term)).skip((long) page * PAGE_SIZE).limit(PAGE_SIZE + 1L).toList();
        return new BlockPage(target.templateGroupId(), cards.subList(0, Math.min(cards.size(), PAGE_SIZE)), cards.size() > PAGE_SIZE);
    }

    /** Describes editable text positions in the chosen section blocks. */
    @GetMapping("/describe")
    public List<Description> describe(@RequestParam(required = false) Integer groupId, @RequestParam(required = false) Integer docId,
            @RequestParam(required = false) Integer tempId, @RequestParam List<String> ids, HttpServletRequest request) {
        PageBuilderLibraryTarget target = PageBuilderLibraryTarget.resolve(groupId, docId, tempId, request);
        if (ids.isEmpty() || ids.size() > 8) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose one to eight block IDs.");
        Map<String, LibraryBlock> selected = selectedBlocks(target, ids);
        Map<String, String> paths = target.templatePaths();
        return ids.stream().map(selected::get).map(block -> new Description(block.card().id(),
                PageBuilderBlockRenderer.describe(block.pickerId(), block.html(), paths))).toList();
    }

    /** Prepares an ordered fragment from the current library and the supplied plain text; it does not save a page. */
    @PostMapping(value = "/prepare", consumes = MediaType.APPLICATION_JSON_VALUE)
    @AiToolDescription(value = "components.ai.tools.page_builder_library_prepare.description", readOnly = true)
    public Prepared prepare(@RequestParam(required = false) Integer groupId, @RequestParam(required = false) Integer docId,
            @RequestParam(required = false) Integer tempId, @Valid @RequestBody Composition composition, HttpServletRequest request) {
        PageBuilderLibraryTarget target = PageBuilderLibraryTarget.resolve(groupId, docId, tempId, request);
        List<String> ids = composition.blocks().stream().map(Selection::id).toList();
        Map<String, LibraryBlock> selected = selectedBlocks(target, ids);
        var blocks = composition.blocks().stream().map(block -> {
            LibraryBlock source = selected.get(block.id());
            return new PageBuilderBlockRenderer.Block(source.pickerId(), source.html(), block.texts());
        }).toList();
        return new Prepared(PageBuilderBlockRenderer.render(blocks, target.templatePaths()));
    }

    private Map<String, LibraryBlock> selectedBlocks(PageBuilderLibraryTarget target, List<String> ids) {
        Set<String> selected = new HashSet<>(ids);
        Set<String> pickerIds = new HashSet<>();
        try {
            for (String id : selected) pickerIds.add(Base64.getEncoder().encodeToString(Base64.getUrlDecoder().decode(id)));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Block unavailable in this library.");
        }
        Map<String, LibraryBlock> found = new HashMap<>();
        for (LibraryBlock block : read(target, pickerIds)) {
            String id = block.card().id();
            if (selected.contains(id) && found.put(id, block) != null)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "The library contains duplicate block IDs.");
        }
        if (!found.keySet().containsAll(selected)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Block unavailable in this library.");
        return found;
    }

    private List<LibraryBlock> read(PageBuilderLibraryTarget target, Set<String> selected) {
        List<LibraryBlock> blocks = new ArrayList<>();
        for (GroupDto group : picker.getLibrarySections(target.templateGroupId(), target.request(), selected)) {
            if (group.getBlocks() != null) {
                for (BlockDto block : group.getBlocks()) {
                    List<String> tags = block.getTags() == null ? List.of() : Arrays.asList(block.getTags());
                    blocks.add(libraryBlock(block.getId(), group.getTextKey(), block.getTextKey(), tags, block.getImagePath(), block.getContent()));
                }
            } else if ("block".equals(group.getAction())) {
                blocks.add(libraryBlock(group.getId(), "", group.getTextKey(), List.of(), group.getImagePath(), group.getContent()));
            }
        }
        return blocks;
    }

    /** Uses URL-safe IDs in REST queries while preserving the original picker ID for data-pb-id. */
    private static LibraryBlock libraryBlock(String pickerId, String group, String title, List<String> tags, String preview, String html) {
        String apiId = Base64.getUrlEncoder().withoutPadding().encodeToString(Base64.getDecoder().decode(pickerId));
        return new LibraryBlock(pickerId, new Card(apiId, "section", group, title, tags, preview), html);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalidBlock(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> unavailable(ResponseStatusException ex) {
        String message = ex.getReason() == null ? ex.getStatusCode().toString() : ex.getReason();
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", message));
    }
}
