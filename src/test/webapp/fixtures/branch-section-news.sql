-- Run after branch-section.sql in the same MariaDB session, before starting the local CMS.
START TRANSACTION;
INSERT INTO perex_groups(perex_group_name,available_groups,domain_id) VALUES (@slug,'',@domainId);
SET @perex=LAST_INSERT_ID();
UPDATE documents SET html_data='autotest perex',perex_group=CONCAT(',',@perex,',') WHERE doc_id=@claims;
INSERT INTO perex_group_doc(doc_id,perex_group_id) VALUES (@claims,@perex);
-- The section landing page has a perex but belongs to a different selection.
UPDATE documents SET html_data='autotest Servis' WHERE group_id=@service AND doc_id<>@claims;
INSERT INTO news_templates(name,template_html,paging_html,paging_position,engine,domain_id)
VALUES (@slug,'<ol id="r9-news">#foreach($item in $news)<li><a href="$actionBean.link($item)">$item.title</a></li>#end</ol>',
        '<nav id="r9-pages" data-count="$totalCount">#foreach($item in $pagesAll)<a href="$item.url">$item.label</a> #end</nav>',1,'velocity',@domainId);
UPDATE documents SET data=CONCAT(data,' !INCLUDE(/components/news/news-velocity.jsp, groupIds=',@root,
    ', alsoSubGroups=true, perexGroup=',@perex,', template=',@slug,
    ', publishType=all, order=title, ascending=true, pageSize=1, paging=true, includeActualDoc=false)!') WHERE group_id=@root;
COMMIT;
SELECT JSON_OBJECT('domain',@domain,'root',@root,'section',@service,'support',@support,'perex',@perex,'branch',@branch,'home',CONCAT('/',@slug,'/'));
