package sk.iway.iwcm.sync.inport;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.banner.BannerDB;
import sk.iway.iwcm.components.banner.model.BannerBean;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.stripes.SyncDirWriterService;
import sk.iway.iwcm.sync.export.Content;
import sk.iway.iwcm.tags.support.ResponseUtils;

/**
 * Import bannerov.
 *
 *@Title        webjet7
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2012
 *@author       $Author: jeeff vbur $
 *@version      $Revision: 1.3 $
 *@created      Date: 15.6.2012 11:08:12
 *@modified     $Date: 2004/08/16 06:26:11 $
 */
public class BannerImporter
{

	private static final String BANNER_PREFIX = "banner_";

	public static List<ContentBannerBean> getBanners(Content content)
	{
		List<ContentBannerBean> bannerBeans = new ArrayList<ContentBannerBean>();
		if (null == content) return bannerBeans;

		for (Numbered<BannerBean> remoteBanner : Numbered.list(content.getBanners()))
		{
			BannerBean localBanner = getLocalBanner(remoteBanner.item);
			bannerBeans.add(new ContentBannerBean(remoteBanner.number, remoteBanner.item, localBanner));
		}
		return bannerBeans;
	}

	public static void importBanners(HttpServletRequest request, Content content, PrintWriter writer) {
		Prop prop = Prop.getInstance(request);
		//
		SyncDirWriterService.prepareProgress(prop.getText("components.syncDirAction.progress.syncingBanners"), "bammersImportCount", prop.getText("components.syncDirAction.progress.syncingBanner") + ": - / -", writer);

		if (null == content) return;

		Map<String, String> selectedBannersMap = SyncDirWriterService.getOptionsMap(BANNER_PREFIX, request);
		if(selectedBannersMap.size() < 1) return;

		int importedBannersCount = 1;
		Iterable<Numbered<BannerBean>> bannersToImport = Numbered.list(content.getBanners());
		int bannersToImportCount = SyncDirWriterService.getCountToHandle(selectedBannersMap, bannersToImport, BANNER_PREFIX);
		boolean bannersChanged = false;

		for (Numbered<BannerBean> banner : bannersToImport)
		{
			if (selectedBannersMap.get(BANNER_PREFIX + banner.number) != null)
			{
				SyncDirWriterService.updateProgress("bammersImportCount", prop.getText("components.syncDirAction.progress.syncingBanner") + ": " + importedBannersCount + " / " + bannersToImportCount, writer);
				importedBannersCount++;

				BannerBean remote = banner.item;
				if (saveLocalBanner(remote)) {
					bannersChanged = true;
				} else {
					String message = prop.getText("components.banner.error") + " (" + remote.getBannerGroup() + ": " + remote.getName() + ")";
					writer.println("<div class='alert alert-danger' role='alert'>" + ResponseUtils.filter(message) + "</div>");
				}
			}
		}
		if (bannersChanged) Cache.getInstance().removeObjectStartsWithName("BannerDB.");
	}

	/**
	 * Vrati banner zodpovedajuci importovanemu (rovnaka skupina a meno), alebo null.
	 *
	 * @param remoteBanner
	 * @return
	 */
	private static BannerBean getLocalBanner(BannerBean remoteBanner)
	{
		List<BannerBean> localBanners = BannerDB.getAllBanners(remoteBanner.getBannerGroup());
		for (BannerBean localBanner : localBanners)
		{
			if (Tools.areSame(remoteBanner.getBannerGroup(), localBanner.getBannerGroup()) && Tools.areSame(remoteBanner.getName(), localBanner.getName()))
			{
				return localBanner;
			}
		}
		return null;
	}

	private static boolean saveLocalBanner(BannerBean remote)
	{
		BannerBean local = getLocalBanner(remote);
		// Assignment row IDs belong to the exporting database.
		if (remote.getDocIds() != null) {
			remote.getDocIds().forEach(assignment -> {
				assignment.setId(null);
				assignment.setBanner(remote);
			});
		}
		if (remote.getGroupIds() != null) {
			remote.getGroupIds().forEach(assignment -> {
				assignment.setId(null);
				assignment.setBanner(remote);
			});
		}
		return BannerDB.saveBanner(remote, local == null ? -1 : local.getBannerId());
	}

}
