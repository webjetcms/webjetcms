package sk.iway.iwcm.doc.ninja;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.GalleryDBTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.tags.support.ResponseUtils;

/** Provides page metadata and URLs to Ninja templates for public pages and editor previews. */
public class Page {
    private Ninja ninja;
    private DocDetails doc;

    public Page(Ninja ninja) {
        this.ninja = ninja;

        // request nemoze byt null
        if (ninja.getRequest() == null) return;

        this.doc = (DocDetails) ninja.getRequest().getAttribute("docDetails");
    }

    public DocDetails getDoc(){
        return doc;
    }

    public String getSeoTitle() {
        String seoTitle = getSeoTitleHtml();
        //also remove HTML if present in title
        seoTitle = Tools.html2text(seoTitle);
        return seoTitle;
    }

    /**
     * Uses field Q as the canonical override when it contains a path or URL.
     *
     * @return canonical URL with the current {@code page} parameter preserved
     */
    public String getCanonical(){
        String canonical = null;
        if(doc!=null){
            if (doc.getFieldQ()!=null && doc.getFieldQ().contains("/")) {
                canonical = filterCanonicalValue(doc.getFieldQ());
            }

            canonical = resolveCanonical(canonical);
        }

        if (Tools.isEmpty(canonical) || "-".equals(canonical)) canonical = getUrl();

        Map<String, String[]> params = getUrlParameters();
        String[] pageParams = params.get("page");
        if(pageParams != null && pageParams.length > 0 && Tools.isNotEmpty(canonical)){
            canonical = Tools.addParameterToUrl(canonical, "page", pageParams[0]);
        }

        return canonical;
    }

    /**
     * Uses the destination folder and unsaved path only for the document supplied by
     * the editor. History previews and public pages keep their published links.
     *
     * @param override filtered field Q value, or {@code null} to use the page link
     * @return resolved link before pagination
     */
    private String resolveCanonical(String override) {
        if (override != null && override.regionMatches(true, 0, "http", 0, 4)) return override;

        // The published URL index cannot resolve a new page or an unsaved change of folder or path.
        HttpServletRequest request = ninja.getRequest();
        if (Boolean.TRUE.equals(request.getAttribute("isPreview")) && request.getAttribute("ShowdocAction.showDocData") == doc
                && Tools.isEmpty(doc.getExternalLink()) && doc.getVirtualPath().startsWith("/")) {
            String domain = Constants.getBoolean("multiDomainEnabled") ? GroupsDB.getInstance().getDomain(doc.getGroupId()) : null;
            String base = Tools.isEmpty(domain) || "default".equals(domain) ? getUrlDomain() : Tools.getScheme(request) + "://" + domain;
            if (Tools.isNotEmpty(override)) return base + override;
            String path = doc.getVirtualPath().replace("*", "").replace("//", "/");
            return base + filterCanonicalValue(path);
        }

        String docLink = DocDB.getInstance().getDocLink(doc.getDocId(), doc.getExternalLink(), true, request);
        if (Tools.isEmpty(override)) return docLink;
        int i = docLink.indexOf("/", 10);
        String domain = i > 0 && i < docLink.length() - 1 ? docLink.substring(0, i) : getUrlDomain();
        return domain + override;
    }

    private static String filterCanonicalValue(String value) {
        return ResponseUtils.filter(value).replace("&amp;", "&");
    }

    public String getSeoTitleHtml() {
        String seoTitle = "";
        if(doc != null) {
            seoTitle = doc.getFieldR();
            if(Tools.isEmpty(seoTitle)){
                seoTitle = doc.getTitle();
            }
        }
        return seoTitle;
    }

    public String getSeoDescription(){
        String seoDesc = "";
        if(doc!=null){
            seoDesc = doc.getFieldS();
            if(Tools.isEmpty(seoDesc)){
                seoDesc = doc.getPerexPre();
            }
        }

        if (Tools.isEmpty(seoDesc)) {
            TempGroup tempGroup = getTempGroup();
            if (tempGroup != null) seoDesc = tempGroup.getDescription();
        }

        return ResponseUtils.filter(seoDesc);
    }

    public String getSeoImage(){
        String seoImage = "";
        if(doc!=null){
            seoImage = doc.getFieldT();
            // Check for both a path separator and file extension; otherwise this is not an image path.
            if (isValidSeoImagePath(seoImage) == false) seoImage = "";
            if(Tools.isEmpty(seoImage)){
                seoImage = doc.getPerexImage();
            }
        }

        if (Tools.isEmpty(seoImage)) {
            TempGroup tempGroup = getTempGroup();
            if (tempGroup != null) seoImage = tempGroup.getSeoImage();
            if (isValidSeoImagePath(seoImage) == false) seoImage = "";
        }

        if (Tools.isEmpty(seoImage)) {
            String defaultSeoImage = ninja.getConfig("defaultSeoImage");
            Temp temp = ninja.getTemp();
            if (Tools.isNotEmpty(defaultSeoImage) && temp != null && Tools.isNotEmpty(temp.getBasePathImg())) {
                seoImage = temp.getBasePathImg() + defaultSeoImage;
            }
        }

        return seoImage;
    }

    public String getSeoImageAlt() {
        String seoImageAlt = "";
        if (doc != null) seoImageAlt = doc.getFieldP();

        if (Tools.isEmpty(seoImageAlt)) {
            TempGroup tempGroup = getTempGroup();
            if (tempGroup != null) seoImageAlt = tempGroup.getSeoImageAlt();
        }

        return ResponseUtils.filter(seoImageAlt);
    }

    /**
     * Returns the width of the SEO image in pixels.
     *
     * @return image width, or 0 if the image is missing or cannot be read
     */
    public int getSeoImageWidth() {
        String seoImage = getSeoImage();
        if (Tools.isEmpty(seoImage) || !FileTools.isFile(seoImage)) return 0;

        int[] dimensions = GalleryDBTools.getImageSize(new IwcmFile(Tools.getRealPath(seoImage)));
        return dimensions != null && dimensions.length > 0 ? dimensions[0] : 0;
    }

    /**
     * Returns the height of the SEO image in pixels.
     *
     * @return image height, or 0 if the image is missing or cannot be read
     */
    public int getSeoImageHeight() {
        String seoImage = getSeoImage();
        if (Tools.isEmpty(seoImage) || !FileTools.isFile(seoImage)) return 0;

        int[] dimensions = GalleryDBTools.getImageSize(new IwcmFile(Tools.getRealPath(seoImage)));
        return dimensions != null && dimensions.length > 1 ? dimensions[1] : 0;
    }

    public String getStringValue(String value, String defaultValue)
    {
        String ret = defaultValue;
        if(Tools.isNotEmpty(value)) ret = value;
        return(ret);
    }

    private TempGroup getTempGroup() {
        if (ninja == null || ninja.getTemp() == null) return null;
        return ninja.getTemp().getGroup();
    }

    private boolean isValidSeoImagePath(String value) {
        return Tools.isNotEmpty(value) && value.contains("/") && value.contains(".");
    }

    public String getRobots(){
        return PathFilter.getXRobotsTagValue(doc);
    }

    public String getUrl(){
        return getUrlDomain() +""+ getUrlPath();
    }

    public String getUrlDomain(){
        return Tools.getBaseHref(ninja.getRequest());
    }

    public String getUrlPath(){
        return PathFilter.getOrigPath(ninja.getRequest());
    }

    /**
     * Returns URL address with Query String (if exists)
     * @return
     */
    public String getUrlPathQString(){
        String path = getUrlPath();
        String qString = (String)ninja.getRequest().getAttribute("path_filter_query_string");
        if (qString != null) path += "?" + qString;
        return path;
    }

    public Map<String, String[]> getUrlParameters() {
        Optional<HttpServletRequest> requestOptional = Optional.ofNullable(ninja.getRequest());
        return requestOptional.isPresent() ? requestOptional.get().getParameterMap() : Collections.emptyMap();
    }

    public String getTitle() {
        return ninja.replaceNbspSingleChar(doc.getTitle());
    }

    public String getPerex() {
        return ninja.replaceNbspSingleChar(doc.getPerex());
    }

    public String getPerexPlace() {
        return ninja.replaceNbspSingleChar(doc.getPerexPlace());
    }
}
