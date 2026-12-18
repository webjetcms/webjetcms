package sk.iway.iwcm.components.translation_keys.rest;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.components.translation_keys.jpa.MissingKeysDto;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;

@RestController
@Datatable
@RequestMapping(value = "/admin/v9/settings/missing-keys")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('edit_text')")
public class MissingKeysRestController extends DatatableRestControllerV2<MissingKeysDto, Long> {

    private TranslationKeyService translationKeyService;

    @Autowired
    public MissingKeysRestController(TranslationKeyService translationKeyService) {
        super(null);
        this.translationKeyService = translationKeyService;
    }

    @Override
    public Page<MissingKeysDto> getAllItems(Pageable pageable) {

        List<MissingKeysDto> items = new ArrayList<>();
        Identity user = getUser();
        if (user != null) {
            Set<MissingKeysDto> missingTexts = Prop.getMissingTexts();
            Set<String> visibleKeys = new HashSet<>(PropDB.filterByPerms(user,
                missingTexts.stream().map(MissingKeysDto::getKey).toList()));
            for (MissingKeysDto dto : missingTexts) {
                if (visibleKeys.contains(dto.getKey()) == false) continue;

                // Missing DTOs belong to the shared cache; assign IDs only to response copies.
                Date lastMissing = dto.getLastMissing();
                MissingKeysDto item = new MissingKeysDto(dto.getKey(),
                    lastMissing == null ? null : new Date(lastMissing.getTime()), dto.getLanguage(), dto.getUrlAddress());
                item.setTranslation(dto.getTranslation());
                item.setId((long) items.size() + 1);
                items.add(item);
            }
        }
        DatatablePageImpl<MissingKeysDto> page = new DatatablePageImpl<>(items);

        Prop prop = Prop.getInstance();
        for(String lng : Constants.getArray("languages"))
            page.addOption("language", prop.getText("language." + lng.toLowerCase()), lng, false);

        return page;
    }

    @Override
    public void beforeSave(MissingKeysDto entity) {
        // Inherited edit publishes BEFORE_SAVE before calling editItem.
        checkTranslationKeyPermission(entity);
    }

    private void checkTranslationKeyPermission(MissingKeysDto entity) {
        Identity user = getUser();
        // Preserve the missing-write contract when no prefix restriction is configured.
        if (user == null || entity == null || (Tools.isNotEmpty(Constants.getStringExecuteMacro("propertiesEnabledKeys"))
                && PropDB.canEdit(user, entity.getKey()) == false)) {
            throw new IllegalArgumentException(getProp().getText("components.translation_key.cantEditThisKey"));
        }
    }

    @Override
	public MissingKeysDto editItem(MissingKeysDto entity, long logId) {
        checkTranslationKeyPermission(entity);
        translationKeyService.saveTranslation(entity.getKey(), entity.getTranslation(), entity.getLanguage());
        setForceReload(true);
        return entity;
	}

	@Override
    public boolean beforeDelete(MissingKeysDto entity) {
        return false;
    }

    @Override
    public boolean processAction(MissingKeysDto entity, String action) {
        if ("deleteAllCacheObjects".equals(action)) {
            Prop.clearMissingTexts();
            return true;
        }
        return false;
    }


}
