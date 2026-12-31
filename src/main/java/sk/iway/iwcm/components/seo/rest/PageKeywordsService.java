package sk.iway.iwcm.components.seo.rest;

import java.text.Normalizer;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.seo.jpa.GooglePositionRepository;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsEntity;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;

/** The editor and SEO administration share one current list per page. */
@Service
@RequiredArgsConstructor
public class PageKeywordsService {
    private static final int MAX_PHRASE_LENGTH = 100;
    private static final Pattern SPACE = Pattern.compile("[\\p{Z}\\t-\\r\\uFEFF]+");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]");

    private final ManagementKeywordsRepository keywords;
    private final GooglePositionRepository positions;
    private final DocDetailsRepository documents;

    public static PageKeywordsService getInstance() {
        return Tools.getSpringBean("pageKeywordsService", PageKeywordsService.class);
    }

    private static String key(String name) {
        return Objects.toString(name, "").toLowerCase(Locale.ROOT);
    }

    static String normalizePhrase(String value) {
        String name = SPACE.matcher(Objects.toString(value, "")).replaceAll(" ").trim();
        return Normalizer.normalize(name, Normalizer.Form.NFC);
    }

    static boolean isValidPhrase(String name) {
        return phraseErrorKey(name) == null;
    }

    private static String phraseErrorKey(String name) {
        if (name.length() > MAX_PHRASE_LENGTH) return "editor.review.phraseTooLong.js";
        if (name.contains(",")) return "editor.review.phraseComma.js";
        if (!WORD.matcher(name).find()) return "editor.review.phraseInvalid.js";
        return null;
    }

    public static List<String> normalize(List<String> values, Prop prop) {
        Map<String, String> unique = new LinkedHashMap<>();
        int index = 0;
        for (String value : values) {
            index++;
            String name = normalizePhrase(value);
            if (name.isEmpty()) continue;
            String errorKey = phraseErrorKey(name);
            if (errorKey != null) {
                throw new IllegalArgumentException(prop.getText(errorKey, String.valueOf(index),
                    String.valueOf(name.length()), String.valueOf(MAX_PHRASE_LENGTH)));
            }
            unique.putIfAbsent(key(name), name);
        }
        return List.copyOf(unique.values());
    }

    private List<String> active(int docId, int domainId) {
        if (docId < 1) return List.of();
        return keywords.findAllByDomainIdAndDocIdOrderByIdAsc(domainId, docId).stream()
            .map(ManagementKeywordsEntity::getName).toList();
    }

    public void load(DocDetails doc, DocEditorFields fields) {
        int groupId = doc.getGroupId();
        if (doc.getHistoryId() > 0) {
            // Phrases belong to the live page even when the revision predates a move.
            Long currentGroup = documents.getGroupId(doc.getDocId());
            if (currentGroup == null) return;
            groupId = currentGroup.intValue();
        }
        int domainId = CloudToolsForCore.getDomainId();
        if (!Objects.equals(domainId, CloudToolsForCore.findDomainIdForGroup(groupId))) return;
        fields.setSeoKeyphrases(active(doc.getDocId(), domainId));
    }

    /** Validate before saving the page. A missing list leaves edits made in SEO untouched. */
    public List<String> prepare(DocDetails doc, int groupId, Prop prop) {
        DocEditorFields fields = doc.getEditorFields();
        if (fields.getSeoKeyphrases() == null) return null;
        int domainId = CloudToolsForCore.getDomainId();
        if (!Objects.equals(domainId, CloudToolsForCore.findDomainIdForGroup(groupId))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        List<String> names = normalize(fields.getSeoKeyphrases(), prop);
        if (doc.getDocId() > 0) {
            // A reordered submission or retry cannot change the order assigned by the database.
            var current = new HashSet<>(active(doc.getDocId(), domainId));
            var original = fields.getSeoOriginal();
            if (!current.equals(new HashSet<>(names)) && (original == null || !current.equals(new HashSet<>(original)))) {
                throw new IllegalArgumentException(prop.getText("components.seo.keywords.conflict"));
            }
        }
        return names;
    }

    private static String setting(String name, String domain) {
        if (Constants.isConstantsAliasSearch() && Tools.isNotEmpty(domain)) {
            String alias = MultiDomainFilter.getDomainAlias(domain);
            String value = Constants.getStringNoDomainAlias((Tools.isEmpty(alias) ? domain : alias) + "-" + name);
            if (Tools.isNotEmpty(value)) return value;
        }
        return Constants.getStringNoDomainAlias(name);
    }

    private static String pageDomain(int groupId) {
        String domain = GroupsDB.getInstance().getDomain(groupId);
        return Tools.isEmpty(domain) ? CloudToolsForCore.getDomainName() : domain;
    }

    /** A folder move can change the measured host even when all sites share domain_id 1. */
    public static boolean changedDomain(int originalGroupId, int groupId) {
        if (originalGroupId == groupId) return false;
        GroupsDB groups = GroupsDB.getInstance();
        return !Objects.equals(groups.getDomain(originalGroupId), groups.getDomain(groupId));
    }

    private static ManagementKeywordsEntity create(int author, int owner) {
        ManagementKeywordsEntity row = new ManagementKeywordsEntity();
        row.setAuthor(author);
        row.setDomainId(owner);
        row.setCreatedTime(new Date());
        return row;
    }

    /** Apply only the differences after a successful save, including a work copy or a new page. */
    @Transactional(transactionManager = "webjet2022TransactionManager")
    public void sync(DocDetails doc, int groupId, List<String> names) {
        int docId = doc.getDocId();
        if (docId < 1) throw new IllegalArgumentException("A saved page is required");
        Integer owner = CloudToolsForCore.findDomainIdForGroup(groupId);
        if (owner == null) return;
        String domain = pageDomain(groupId);
        Map<String, String> missing = new LinkedHashMap<>();
        if (names != null) {
            for (String name : names) missing.put(key(name), name);
        }
        // A page keeps its docId when moved. Retire the old domain's assignments without transferring measurements.
        for (ManagementKeywordsEntity row : keywords.findAllByDocId(docId)) {
            if (!owner.equals(row.getDomainId())) {
                retire(row);
                continue;
            }
            String name = names == null ? row.getName() : missing.remove(key(row.getName()));
            if (name == null) {
                retire(row);
                continue;
            }
            if (!name.equals(row.getName()) || !Objects.equals(row.getDomain(), domain)) {
                keywords.save(updateMeasurement(row, name, domain, row.getSearchBot(), doc.getAuthorId()));
            }
        }
        if (missing.isEmpty()) return;
        String searchBot = setting("seo.defaultSearchBot", domain);
        boolean trackPosition = Boolean.parseBoolean(setting("seo.trackNewPageKeywords", domain));
        for (String name : missing.values()) {
            ManagementKeywordsEntity row = create(doc.getAuthorId(), owner);
            row.setName(name);
            row.setDocId(docId);
            row.setDomain(domain);
            row.setSearchBot(searchBot);
            row.setTrackPosition(trackPosition);
            keywords.save(row);
        }
    }

    /** A rename can cover just one language root. Check each page's effective host after the folder reload. */
    @Transactional(transactionManager = "webjet2022TransactionManager")
    public void renameDomain(String oldDomain, String newDomain) {
        DocDB docs = DocDB.getInstance();
        GroupsDB groups = GroupsDB.getInstance();
        for (var row : keywords.findAssignmentsForRename(oldDomain, newDomain)) {
            DocDetails doc = docs.getBasicDocDetails(row.getDocId(), false);
            if (doc == null) continue;
            String host = groups.getDomain(doc.getGroupId());
            if (!oldDomain.equalsIgnoreCase(host) && !newDomain.equalsIgnoreCase(host)) continue;
            Integer owner = CloudToolsForCore.findDomainIdForGroup(doc.getGroupId());
            if (owner == null) continue;
            // Moving the lowest language root can change the partition even for pages that kept their host.
            if (newDomain.equalsIgnoreCase(host) && oldDomain.equalsIgnoreCase(row.getDomain())) {
                row = updateMeasurement(row, row.getName(), newDomain, row.getSearchBot(), doc.getAuthorId());
            } else if (!host.equalsIgnoreCase(row.getDomain()) || owner.equals(row.getDomainId())) continue;
            row.setDomainId(owner);
            keywords.save(row);
        }
    }

    /** The controller checks the keyword's domain and edit permission on the selected page. */
    @Transactional(transactionManager = "webjet2022TransactionManager")
    public ManagementKeywordsEntity saveKeyword(ManagementKeywordsEntity input, ManagementKeywordsEntity old,
            DocDetails target, int author, Prop prop) {
        int owner = CloudToolsForCore.getDomainId();
        if (target != null) {
            if (!Objects.equals(CloudToolsForCore.findDomainIdForGroup(target.getGroupId()), owner))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            for (var row : keywords.findAllByDomainIdAndDocIdOrderByIdAsc(owner, target.getDocId())) {
                if (old != null && row.getId().equals(old.getId())) continue;
                if (key(row.getName()).equals(key(input.getName()))) {
                    throw new IllegalArgumentException(prop.getText("components.seo.keywords.invalid"));
                }
            }
        }

        Boolean track = input.getTrackPosition();
        if (track == null) track = old == null || Boolean.TRUE.equals(old.getTrackPosition());
        String domain = target == null ? input.getDomain() : pageDomain(target.getGroupId());
        ManagementKeywordsEntity row = updateMeasurement(old == null ? create(author, owner) : old,
            input.getName(), domain, input.getSearchBot(), author);
        row.setTrackPosition(track);
        row.setDocId(target == null ? null : target.getDocId());
        return keywords.saveAndFlush(row);
    }

    private static boolean sameDomain(String first, String second) {
        if (key(first).equals(key(second))) return true;
        String host = SeoService.measuredHost(first);
        return host != null && host.equals(SeoService.measuredHost(second));
    }

    /** Positions belong to a specific expression, host and search engine. */
    private ManagementKeywordsEntity updateMeasurement(ManagementKeywordsEntity row, String name, String domain,
            String searchBot, int author) {
        boolean sameMeasurement = key(name).equals(key(row.getName())) && sameDomain(domain, row.getDomain())
            && key(searchBot).trim().equals(key(row.getSearchBot()).trim());
        if (row.getId() != null && !sameMeasurement && measured(row)) {
            ManagementKeywordsEntity replacement = create(author, row.getDomainId());
            replacement.setDocId(row.getDocId());
            replacement.setTrackPosition(row.getTrackPosition());
            detachMeasured(row);
            row = replacement;
        }
        row.setName(name);
        row.setDomain(domain);
        row.setSearchBot(searchBot);
        return row;
    }

    private boolean measured(ManagementKeywordsEntity row) {
        return (row.getActualPosition() != null && row.getActualPosition() > 0) || positions.existsByKeywordId(row.getId().intValue());
    }

    private void detachMeasured(ManagementKeywordsEntity row) {
        row.setDocId(null);
        row.setTrackPosition(false);
        keywords.save(row);
    }

    /** Preserve measured expressions as disabled standalone rows, never relabel their measurements. */
    @Transactional(transactionManager = "webjet2022TransactionManager")
    public boolean retire(ManagementKeywordsEntity row) {
        if (!measured(row)) {
            keywords.delete(row);
            return true;
        }
        if (row.getDocId() != null || Boolean.TRUE.equals(row.getTrackPosition())) detachMeasured(row);
        return false;
    }

    @Transactional(transactionManager = "webjet2022TransactionManager")
    public void removePage(int docId) {
        keywords.findAllByDocId(docId).forEach(this::retire);
    }
}
