package cn.bluejoe.elfinder.controller.executors;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import org.json.JSONObject;

import cn.bluejoe.elfinder.controller.executor.AbstractJsonCommandExecutor;
import cn.bluejoe.elfinder.controller.executor.FsItemEx;
import cn.bluejoe.elfinder.service.FsService;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.system.elfinder.IwcmFsVolume;
import sk.iway.iwcm.users.UsersDB;

/** Lists immediate subfolders or searches an authorized volume from its mounted root. */
public class TreeCommandExecutor extends AbstractJsonCommandExecutor
{
	@Override
	public void execute(FsService fsService, HttpServletRequest request, ServletContext servletContext, JSONObject json)
			throws Exception
	{
		String target = request.getParameter("target");

		FsItemEx fsi = super.findItem(fsService, target);
		String query = request.getParameter("treeSearchValue");
		if (query != null && !query.isBlank()) {
			try {
				// Start at the mounted root so its domain and folder filters apply.
				Identity user = UsersDB.getCurrentUser(request);
				if (user == null || fsi == null || !target.equals(fsService.getHash(fsi.getVolume().getRoot()))
						|| ("iwcm_2".equals(fsi.getVolumeId()) && user.isDisabledItem("menuFbrowser"))) {
					json.put("error", "errPerm");
					return;
				}
				FolderSearchResult result = searchFolders(fsi, query, request.getParameter("treeSearchType"));
				json.put("tree", files2JsonArray(request, result.folders().values()));
				json.put("treeSearchMatches", result.matches());
				json.put("treeSearch", true);
			} catch (IOException | UncheckedIOException ex) {
				json.put("error", "errOpen");
			}
			return;
		}
		Map<String, FsItemEx> files = new HashMap<>();
		super.addSubfolders(files, fsi);

		json.put("tree", files2JsonArray(request, files.values()));
	}

    record FolderSearchResult(Map<String, FsItemEx> folders, Set<String> matches) { }

    private static String searchText(String value) {
        return DB.internationalToEnglish(IwcmFsVolume.normalizeUnicode(value)).toLowerCase(Locale.ROOT);
    }

    /**
     * Searches the names shown in the navigation tree, skipping unreadable folders and symbolic links.
     * The client expands ancestors but highlights only the folders whose own names match.
     *
     * @param root authorized volume root, matched by its display name
     * @param query folder name to match after case and accent normalization
     * @param matchType {@code startwith}, {@code endwith} or {@code equals}, otherwise substring matching
     * @return the folders needed to display the tree and the hashes to highlight
     * @throws IOException if a folder cannot be read or the search exceeds its time or folder limit
     */
    static FolderSearchResult searchFolders(FsItemEx root, String query, String matchType) throws IOException {
        Map<String, FsItemEx> folders = new LinkedHashMap<>();
        Map<String, FsItemEx> parents = new HashMap<>();
        Set<String> matches = new HashSet<>();
        ArrayDeque<FsItemEx> pending = new ArrayDeque<>();
        String rootHash = root.getHash();
        pending.add(root);
        String wanted = searchText(query.trim());
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!pending.isEmpty()) {
            if (System.nanoTime() > deadline) throw new IOException("errTimeout");
            FsItemEx folder = pending.removeFirst();
            if (folder.hasSymbolicLink() || !folder.isFolder() || !folder.isReadable(folder)) continue;
            String name = searchText(folder.isRoot() ? folder.getVolumnName() : folder.getName());
            boolean match = switch (matchType == null ? "contains" : matchType) {
                case "startwith" -> name.startsWith(wanted);
                case "endwith" -> name.endsWith(wanted);
                case "equals" -> name.equals(wanted);
                default -> name.contains(wanted);
            };
            if (match) {
                matches.add(folder.getHash());
                FsItemEx ancestor = folder;
                while (ancestor != null && folders.putIfAbsent(ancestor.getHash(), ancestor) == null) {
                    ancestor = parents.get(ancestor.getHash());
                }
            }
            for (FsItemEx child : folder.listChildren()) {
                if (!child.isFolder()) continue;
                String hash = child.getHash();
                if (hash.equals(rootHash) || parents.putIfAbsent(hash, folder) != null) continue;
                // Bound the queue even when a single parent has thousands of child folders.
                if (parents.size() >= 10_000 || System.nanoTime() > deadline) throw new IOException("errTimeout");
                pending.addLast(child);
            }
        }
        return new FolderSearchResult(folders, matches);
    }
}
