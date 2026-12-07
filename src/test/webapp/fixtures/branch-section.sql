-- MariaDB browser fixture. Set @slug to a fresh URL segment and @domain / @domainId to the test domain.
START TRANSACTION;
SET @template = (SELECT temp_id FROM templates WHERE forward='/templates/aceintegration/jet/blank.jsp' LIMIT 1);
INSERT INTO groups(group_name,navbar,url_dir_name,domain_name,temp_id,parent_group_id,menu_type,logged_menu_type)
VALUES (@slug,@slug,@slug,@domain,@template,0,1,-1);
SET @root=LAST_INSERT_ID();
INSERT INTO groups(group_name,navbar,url_dir_name,domain_name,temp_id,parent_group_id,menu_type,logged_menu_type)
VALUES ('Služby','Služby','sluzby',@domain,@template,@root,1,-1);
SET @services=LAST_INSERT_ID();
INSERT INTO groups(group_name,navbar,url_dir_name,domain_name,temp_id,parent_group_id,menu_type,logged_menu_type)
VALUES ('Podpora','Podpora','podpora',@domain,@template,@root,1,-1);
SET @support=LAST_INSERT_ID();
INSERT INTO groups(group_name,navbar,url_dir_name,domain_name,temp_id,parent_group_id,menu_type,logged_menu_type)
VALUES ('Servis','Servis','servis',@domain,@template,@services,1,-1);
SET @service=LAST_INSERT_ID();
INSERT INTO documents(title,navbar,data,data_asc,group_id,temp_id,available,show_in_menu,virtual_path,author_id,date_created)
VALUES (@slug,@slug,CONCAT('<div id="r7-menu">!INCLUDE(/components/menu/menu_ul_li.jsp, rootGroupId=',@root,', openAllItems=true, maxLevel=5, classes=full)!</div>'),
    '',@root,@template,1,1,CONCAT('/',@slug,'/'),2,NOW());
UPDATE groups SET default_doc_id=LAST_INSERT_ID() WHERE group_id=@root;
INSERT INTO documents(title,navbar,data,data_asc,group_id,temp_id,available,show_in_menu,url_inherit_group,virtual_path,author_id,date_created)
VALUES ('Servis','Servis','autotest R7 Servis','',@service,@template,1,1,1,CONCAT('/',@slug,'/sluzby/servis/'),2,NOW());
UPDATE groups SET default_doc_id=LAST_INSERT_ID() WHERE group_id=@service;
INSERT INTO documents(title,navbar,data,data_asc,group_id,temp_id,available,show_in_menu,url_inherit_group,editor_virtual_path,virtual_path,author_id,date_created)
VALUES ('Reklamácie','Reklamácie','Telefón pre reklamácie: 02/5550 0101','',@service,@template,1,1,1,'reklamacie.html',CONCAT('/',@slug,'/sluzby/servis/reklamacie.html'),2,NOW());
SET @claims=LAST_INSERT_ID();
INSERT INTO branches(domain_id,name,state,created_by,updated_by,created_at,updated_at)
VALUES (@domainId,@slug,'DRAFT',2,2,NOW(),NOW());
SET @branch=LAST_INSERT_ID();
COMMIT;
SELECT JSON_OBJECT('domain',@domain,'root',@root,'section',@service,'support',@support,'page',@claims,'branch',@branch,'home',CONCAT('/',@slug,'/'));
