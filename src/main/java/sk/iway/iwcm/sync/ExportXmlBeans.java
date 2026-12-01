package sk.iway.iwcm.sync;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import sk.iway.iwcm.components.banner.BannerEditorFields;
import sk.iway.iwcm.components.banner.model.BannerBean;
import sk.iway.iwcm.components.banner.model.BannerWebDocBean;
import sk.iway.iwcm.components.banner.model.BannerWebGroupBean;
import sk.iway.iwcm.components.file_archiv.FileArchivatorBean;
import sk.iway.iwcm.components.monitoring.jpa.ExecutionEntry;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupEditorField;
import sk.iway.iwcm.doc.PerexGroupBean;
import sk.iway.iwcm.doc.TemplateDetailEditorFields;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.editor.DocNoteBean;
import sk.iway.iwcm.gallery.GalleryBean;
import sk.iway.iwcm.gallery.GalleryDimension;
import sk.iway.iwcm.inquiry.AnswerForm;
import sk.iway.iwcm.inquiry.InquiryBean;
import sk.iway.iwcm.sync.export.Content;
import sk.iway.iwcm.system.ConfDetails;
import sk.iway.iwcm.system.UpdateDBBean;
import sk.iway.iwcm.update.VersionBean;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.spirit.model.Media;
import sk.iway.spirit.model.MediaGroupBean;

/** The WebJET data beans and properties supported by the legacy XML export format. */
final class ExportXmlBeans {
    private static final Map<String, Class<?>> TYPES = new HashMap<>();
    private static final Map<Class<?>, Map<String, PropertyDescriptor>> PROPERTIES = new HashMap<>();

    static {
        register(DocDetails.class,
                "authorEmail authorName authorPhoto data dataAsc docLink editorFields editorVirtualPath"
                + " eventDateDate eventDateString eventTimeString externalLink fieldA fieldB fieldC fieldD fieldE"
                + " fieldF fieldG fieldH fieldI fieldJ fieldK fieldL fieldM fieldN fieldO fieldP fieldQ fieldR"
                + " fieldS fieldT fileName fullPath historyApproveDate historyApprovedByName"
                + " historyDisapprovedByName historySaveDate htmlData htmlHead navbar passwordProtected"
                + " perexGroupString perexImage perexPlace publishEndDate publishEndString publishEndTimeString"
                + " publishStartDate publishStartString publishStartStringExtra publishStartTimeString"
                + " syncDefaultForGroupId syncRemotePath tempName title virtualPath",
                "authorId available cacheable dateCreated disableAfterEnd docId eventDate followLinks"
                + " footerDocId forumCount generateUrlFromTitle groupId headerDocId historyActual"
                + " historyApprovedBy historyAwaitingApprove historyDisapprovedBy historyId id lazyLoaded"
                + " loggedShowInMenu loggedShowInNavbar loggedShowInSitemap logonPageDocId menuDocId perexGroup"
                + " perexGroups publicable publishAfterStart publishEnd publishStart requireSsl rightMenuDocId"
                + " rootGroupL1 rootGroupL2 rootGroupL3 searchable showInMenu showInNavbar showInSitemap"
                + " sortPriority syncId syncStatus tempFieldADocId tempFieldBDocId tempFieldCDocId tempFieldDDocId"
                + " tempId urlInheritGroup viewsTotal");
        register(GroupDetails.class,
                "domainName editorFields fieldA fieldB fieldC fieldD fullPath groupName htmlHead installName"
                + " lng navbar navbarName passwordProtected urlDirName",
                "defaultDocId forceTheUseOfGroupTemplate groupId hiddenInAdmin internal isDelete linkGroupId"
                + " loggedMenuType loggedShowInNavbar loggedShowInSitemap logonPageDocId menuType"
                + " newPageDocIdTemplate parentGroupId schedulerId showInNavbar showInSitemap sortPriority syncId"
                + " syncStatus tempId");
        register(TemplateDetails.class,
                "afterBodyData availableGrooupsList availableGroups baseCssPath css editorFields footerDocData"
                + " forward headerDocData inlineEditingMode lng menuDocData objectADocData objectBDocData"
                + " objectCDocData objectDDocData rightMenuDocData tempName templateInstallName templatesGroupName",
                "disableSpamProtection footerDocId headerDocId menuDocId moveStyleToHead objectADocId"
                + " objectBDocId objectCDocId objectDDocId pocetPouziti rightMenuDocId tempId templatesGroupId"
                + " urlRemoveSpojkyMode");
        register(PerexGroupBean.class,
                "availableGroups fieldA fieldB fieldC fieldD fieldE fieldF perexGroupName perexGroupNameCho"
                + " perexGroupNameCz perexGroupNameDe perexGroupNameEn perexGroupNameEsp perexGroupNameHu"
                + " perexGroupNamePl perexGroupNameRu perexGroupNameSk",
                "perexGroupId");
        register(UserGroupDetails.class,
                "userGroupComment userGroupName",
                "allowUserEdit emailDocId priceDiscount requireApprove requireEmailVerification userGroupId"
                + " userGroupType");
        register(DocNoteBean.class, "created note", "docId historyId id rowNum userId");
        register(Media.class,
                "fieldA fieldB fieldC fieldD fieldE fieldF groups lastUpdate mediaFkTableName mediaGroup"
                + " mediaInfoCz mediaInfoDe mediaInfoEn mediaInfoSk mediaLink mediaThumbLink mediaTitleCz"
                + " mediaTitleDe mediaTitleEn mediaTitleSk",
                "domainId id mediaFkId mediaId mediaSortOrder rowNum");
        register(MediaGroupBean.class, "availableGroups mediaGroupName relatedPages", "id mediaGroupId rowNum");
        register(GalleryBean.class,
                "allowedDomains author bigDimension bigLength imageName imagePath imageSource longDescription"
                + " nextImage originalImage prevImage shortDescription uploadDate",
                "cyclicViewing imageId perexGroup selectedHeight selectedWidth selectedX selectedY sendCount"
                + " sortPriority");
        register(GalleryDimension.class,
                "author galleryDate galleryName galleryPath galleryPerex watermarkPlacement watermarkSaturation",
                "galleryId galleryViews");
        register(InquiryBean.class, "answers canAnswer question", "imagesLength multiple totalClicksMultiple");
        register(AnswerForm.class,
                "answerString answerTextFail answerTextOk dateFrom dateFromTime dateTo dateToTime group"
                + " imagePath imgRootDir percentageString questionString url",
                "active answerClicks answerID hours images multiple percentage questionID selectedAnswers"
                + " totalClicks");
        register(BannerBean.class,
                "bannerGroup bannerLocation bannerRedirect campaignTitle clickTag dateFrom dateTo dayDate"
                + " descriptionText docIds editorFields fieldA fieldB fieldC fieldD fieldE fieldF groupIds"
                + " htmlCode imageLink imageLinkMobile name nameLink primaryHeader primaryLinkTarget"
                + " primaryLinkTitle primaryLinkUrl secondaryHeader secondaryLinkTarget secondaryLinkTitle"
                + " secondaryLinkUrl statDate target visitorCookieGroup",
                "active bannerId bannerType clientId domainId frameRate height id maxClicks maxViews"
                + " onlyWithCampaign priority rowNum statClicks statViews width");
        register(FileArchivatorBean.class,
                "category dateInsert dateUploadLater domain emails fieldA fieldB fieldE fileName filePath md5"
                + " note product productCode referenceToMain validFrom validTo virtualFileName",
                "domainId extendedDataId fieldC fieldD fileArchiveId fileSize globalId id indexFile orderId"
                + " priority referenceId rowNum showFile uploaded userId");
        register(ConfDetails.class, "dateChanged description modules name value");
        register(VersionBean.class, "note product version");
        register(UpdateDBBean.class, "author date desc mssql mysql oracle pgsql");
        register(TemplateDetailEditorFields.class, "", "mergeTemplates mergeToTempId");
        register(DocEditorFields.class,
                "attrGroup baseCssLink editingMode editingModeLink fieldsDefinitionAutocompleteUrl"
                + " fieldsDefinitionClassName fieldsDefinitionKeyPrefix groupCopyDetails groupDetails media"
                + " redactorNote rowClass statusIcons statusIconsList",
                "disableAfterEnd emails fieldsDefinitionEntityId permisions plannedHistoryId plannedMedia"
                + " publishAfterStart requestPublish");
        register(GroupEditorField.class,
                "defaultDocDetails fieldsDefinitionAutocompleteUrl fieldsDefinitionClassName"
                + " fieldsDefinitionKeyPrefix groupSchedulerChangeHistory groupSchedulerPlannedChanges"
                + " logonPage parentGroupDetails publishDate rowClass statusIconsList",
                "emails fieldsDefinitionEntityId forceDomainNameChange forceInternalToSubgroups"
                + " forceLngToSubFolders forceLoggedMenuTypeSubfolders forceLoggedNavbarSubfolders"
                + " forceLoggedSitemapSubfolders forceMenuTypeSubfolders forceNavbarSubfolders"
                + " forceNewPageDocIdTemplateSubFolders forcePriorityRecalculation forceSitemapSubfolders"
                + " forceTemplateToSubgroupsAndPages forceUrlDirNameChange passwordProtectedSubFolders permisions"
                + " publishPlan useDefaultLogonPage");
        register(BannerEditorFields.class,
                "fieldsDefinitionAutocompleteUrl fieldsDefinitionClassName fieldsDefinitionKeyPrefix rowClass"
                + " statusIconsList",
                "fieldsDefinitionEntityId viewable");
        register(BannerWebDocBean.class, "banner", "docId id rowNum");
        register(BannerWebGroupBean.class, "banner", "groupId id rowNum");
        register(ExecutionEntry.class,
                "whatWasExecuted",
                "maximumExecutionTime memoryConsumptionPeek minimumExecutionTime numberOfCacheHits numberOfHits"
                + " totalMemoryConsumed totalTimeOfCacheExecutions totalTimeOfExecutions validMemoryMeasurements");
        register(Content.class, "banners docFiles files galleryImages galleryInfos inquiries");
        register(Content.File.class, "virtualPath zipPath", "size time");
        register(Content.GalleryInfo.class, "dim dimNormal info");

        TYPES.put("sk.iway.updater.VersionBean", VersionBean.class);
        TYPES.put("sk.iway.iwcm.system.monitoring.ExecutionEntry", ExecutionEntry.class);
    }

    private ExportXmlBeans() {}

    static Class<?> find(String className) {
        return TYPES.get(className);
    }

    static PropertyDescriptor property(Class<?> beanType, String propertyName) throws IOException {
        PropertyDescriptor property = PROPERTIES.getOrDefault(beanType, Map.of()).get(propertyName);
        if (property == null) throw new IOException("Unsupported XML property on " + beanType.getSimpleName());
        return property;
    }

    private static void register(Class<?> type, String writeOnly) {
        register(type, writeOnly, "");
    }

    /**
     * XMLEncoder occasionally references a bean's default value by ID. Only the listed local
     * value getters may be read. Other bean getters can load live records or file metadata.
     */
    private static void register(Class<?> type, String writeOnly, String readableDefaults) {
        Set<String> writable = Set.of(writeOnly.split(" "));
        Set<String> readable = Set.of(readableDefaults.split(" "));
        Map<String, PropertyDescriptor> properties = new HashMap<>();
        try {
            for (PropertyDescriptor p : Introspector.getBeanInfo(type, Object.class, Introspector.IGNORE_ALL_BEANINFO).getPropertyDescriptors()) {
                Method write = p.getWriteMethod();
                boolean canRead = readable.contains(p.getName());
                if (write == null || Modifier.isStatic(write.getModifiers()) || (!writable.contains(p.getName()) && !canRead)) continue;
                if (type == GroupDetails.class && p.getName().equals("defaultDocId")) {
                    // The normal setter may fetch a live page to generate a navbar during import.
                    write = GroupDetails.class.getMethod("setDefaultDocIdNoNavbar", int.class);
                }
                Method read = canRead ? p.getReadMethod() : null;
                properties.put(p.getName(), new PropertyDescriptor(p.getName(), read, write));
            }
        } catch (IntrospectionException | NoSuchMethodException e) {
            throw new ExceptionInInitializerError(e);
        }
        TYPES.put(type.getName(), type);
        PROPERTIES.put(type, Map.copyOf(properties));
    }
}
