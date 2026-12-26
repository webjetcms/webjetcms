# Search

Offer visitors the ability to search quickly and accurately right on your site. Insert a search form and search results display that allows you to set the directory, number of records per page, and how to organize them. Harness the power of database search or use Lucene/Elastic Search for inflected searches. Text searches of `doc(x), xls(x), ppt(x), pdf, xml a txt` files are also supported.

## Application settings

In the settings you can set:

- Search type - Database, Lucene, semantic, or hybrid search can be used for a specific embedded application. The value **By configuration** will use the global configuration variable `searchType`.
- Add RAG answer - turns on displaying AI answers above search results if the `ragAnswerAllowed` variable is globally enabled and semantic or hybrid search is used.
- Directory - ID of website folders for searching, also searches in subfolders
- Number of links per page - number of entries per search page
- Check for duplicates - if a website is located in multiple folders, duplicate checking is enabled. This increases the load on the server.
- Sort by - Priority, Name, Date Modified
- Insert - form, results, together - sets the type of inserted part, if you want to have a separate search field, e.g. in the header, insert the form separately and the search results separately. When setting the value Form, you need to enter the ID of the page with the search results.

![](editor.png)

### Setting up file searches

If you want to search in files as well, you need to [set up file indexing](../../files/fbrowser/folder-settings/README.md#indexing) in the Explorer section and on the given file folder and run initial indexing.

### Setting the search type

The system supports the following search types:

- **Database search** – a standard type of search using a database server.
  - Used by default if no other type is set. It can be explicitly set to the value `searchType` by the configuration variable `db`.
- **Lucene** – search using the [Lucene](https://lucene.apache.org/) library, which also forms the basis of the Elastic Search system.
  - Set the configuration variable `luceneAsDefaultSearch` to the value `true`, or the variable `searchType` to the value `lucene`.
  - Before the first search, [create a web page index](#creating-a-website-index) on each node that uses Lucene.
- **Semantic search** – search by text meaning.
  - Set the variable `searchType` to the value `semantic`, or select the type directly in the application. Enable semantic search by setting the variable `ragSemanticSearchEnabled` to `true`.
  - Read more in the [Semantic Search](../semantic-search/README.md) section.
- **Hybrid search** – combines semantic search with fulltext over indexed parts of the text.
  - Set the variable `searchType` to the value `hybrid`, or select the type directly in the application. Both `ragSemanticSearchEnabled=true` and `ragHybridSearchEnabled=true` must be enabled.
  - Read more in the [Semantic Search](../semantic-search/README.md) section.

!>**Warning:** The configuration variable `luceneAsDefaultSearch` has a higher priority than the variable `searchType`. So if `luceneAsDefaultSearch=true` is set, Lucene will be used regardless of the value set for the variable `searchType`.

A RAG answer is not a separate type of search. It is an addition to semantic or hybrid search that generates a short answer from the context found and displays it before the list of results.

When performing a database search (`db`), the visitor's user groups are checked on the selected results page. If the page does not have its own groups, its folder groups are used, followed by the default `passwordProtectedAutoId`. Inaccessible pages are skipped. Therefore, the number of items displayed may be less than the total number of matches.

### Comparison of search types

| | Database (`db`) | Lucene | Semantic (`semantic`) | Hybrid (`hybrid`) |
| --- | --- | --- | --- | --- |
| Technology | SQL LIKE / FULLTEXT | `Apache Lucene` | Embeddings of the set AI provider + vector search | vector search + fulltext over chunks |
| Match | Keywords | Keywords + inflection | Semantic meaning | Semantic meaning and exact words |
| Results without word matches | No | Partially | Yes | Yes |
| Suitable for short queries | Limited | Yes | Partially | Yes |
| Requirements | Primary DB | Lucene index | PostgreSQL with pgvector, MariaDB Vector or SQL Server 2025+ + AI provider with embedding support | PostgreSQL with pgvector, MariaDB Vector or SQL Server 2025+ + AI provider with embedding support |
| Price | Free | Free | Depending on the chosen provider and model | Depending on the chosen provider and model |

### Lucene index repository

The index directory is specified by the configuration variable `luceneIndexDir`. **Each cluster node needs its own directory** for all its domains. Language indexes are in subdirectories, such as `sk/` and `en/`. Restart WebJET CMS when changing the setting.

| `luceneIndexDir` value | Index location on node `node1` |
| --- | --- |
| `auto` (default) with global `cloudStaticFilesDir=/mnt/cluster/static-files/` | `/mnt/cluster/static-files/WEB-INF/lucene_index/node1/` |
| `auto` without global `cloudStaticFilesDir` | The original `/WEB-INF/lucene_index/` directory in the web application |
| `/WEB-INF/my-index/` | The specified virtual path in the web application |
| `file:/var/lib/webjet/lucene/` | Absolute path on the node's local disk |
| `file:/mnt/index/{CLUSTER_NAME}/` | `/mnt/index/node1/` on shared storage |

A custom path takes precedence over the automatic location. If you want to set a different path on one node, use, for example, `-DwebjetLuceneIndexDir=file:/var/lib/webjet/lucene/` when starting the JVM. Without the `file:` prefix, WebJET CMS will evaluate the path as virtual. You can use the `{CLUSTER_NAME}` tag in both types of paths.

#### Node name and directory lock

When automatically placing on external storage and replacing `{CLUSTER_NAME}`, WebJET CMS uses the node name `clusterMyNodeName` specified at startup. For example, in a cluster with [exact node list](../../../install/config/README.md#exact-list-of-nodes) the parameter `-DwebjetNodeId=1` corresponds to the name `node1`. Use letters without diacritics, numbers, a hyphen and an underscore in the name. A period is allowed from the second character. A standalone installation without a node name uses `standalone`. If the name is missing in the cluster, WebJET CMS will not open the automatic external directory.

In [mode `clusterNames=auto`](../../../install/config/README.md#auto-mode) check that the node names are unique even after truncation. If in Kubernetes the pod names only differ at the end, set `clusterHostnameTrimFromEnd=true`. WebJET CMS will use the last 16 characters of the hostname.

The index directory must be writable even on the node that is only searching. When the index is used for the first time, WebJET CMS locks the file `.webjet-lucene.lock` until the application is stopped. File locking between nodes must work on shared storage. If the directory is already locked or the external storage is unavailable, WebJET CMS will not open the index and will log the error. When setting `auto`, the specified root directory `cloudStaticFilesDir` must already exist.

#### Replacing pods in Kubernetes

If the node name changes when replacing a pod, when setting `auto` with external storage or when using `{CLUSTER_NAME}`, the index directory will also change. WebJET CMS creates an empty directory, but **does not automatically create the missing index**. Until you [create or migrate the index](#index-movement-during-update) on the new node, Lucene search will not work on it. If you want to continue using the index after replacing the pod, ensure a stable and unique node name and persistent storage.

**Defunct node directories remain** on persistent storage. WebJET CMS does not automatically remove them, so they can fill up disk space on repeated deployments. For regular maintenance, compare the directories in `WEB-INF/lucene_index/` with the node list. After the rollback period has passed, only remove directories of permanently retired nodes that are no longer used by any instance. The age of the files alone, or the presence of the `.webjet-lucene.lock` file, is not sufficient to determine whether the index is in use.

#### Creating a website index

**On the admin node**, log in as an administrator with access to the web pages and open `/components/search/lucene_console.jsp` directly on that node. Select **Pages**, select a language, and click **Index**. Repeat this process for each language you want to use.

**On public nodes without administration** the console is not available. In a cluster, you can start indexing from the administration node. In [Settings → Automated Tasks](../../../admin/settings/cronjob/README.md) add a task with these settings.

- **Task name** – for example `Indexovanie Lucene`
- **Task** – `sk.iway.iwcm.system.fulltext.jobs.DocumentsIndexing`
- **Task parameters** – separate language codes with the `|` character, for example `sk|en` for Slovak and English.
- **Running on node** – select `all-public` for all public nodes or a specific node name. To create the index on administrative nodes as well, select `all`.
- **Enabled** - for a one-time manual run, uncheck to prevent the scheduler from repeating indexing.

Save the task, select it in the list, and click the button with the server icon **Run on the specified node**. The play button will run the task on the current node only.

After indexing is complete, verify on each target node that you find a known page in each specified language.

#### Index movement during update

WebJET CMS **does not move existing indexes automatically**. If the location changes, perform one of the following steps on each node.

- **Create a new index** - if you are using custom dictionaries, first transfer the `lemmas/` and `synonyms/` folders. After starting the node [create a website index](#creating-a-website-index) via the console or automated task depending on the node type.
- **Move original index** - with the node stopped, move the contents of its original directory to the new one. Keep the language subdirectories and the `lemmas/` and `synonyms/` folders if you use them.

Verify search results in each language used before putting the node into operation.

## View the application

![](search.png)
