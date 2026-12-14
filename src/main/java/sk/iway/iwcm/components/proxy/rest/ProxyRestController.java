package sk.iway.iwcm.components.proxy.rest;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.proxy.ProxyDB;
import sk.iway.iwcm.components.proxy.ProxyTarget;
import sk.iway.iwcm.components.proxy.jpa.ProxyBean;
import sk.iway.iwcm.components.proxy.jpa.ProxyRepository;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.ProcessItemAction;

@RestController
@RequestMapping("/admin/rest/proxy")
@PreAuthorize("@WebjetSecurityService.hasPermission('cmp_proxy')")
@Datatable
public class ProxyRestController extends DatatableRestControllerV2<ProxyBean, Long> {

    @Autowired
    public ProxyRestController(ProxyRepository proxyRepository) {
        super(proxyRepository);
    }

    @Override
    public ProxyBean getOneItem(long id) {

        if(id != -1) return super.getOneItem(id);

        ProxyBean entity = new ProxyBean();
        entity.setRemotePort(80);
        entity.setEncoding("utf-8");
        entity.setProxyMethod("ProxyByHttpClient");
        entity.setIncludeExt(".htm,.html,.php,.asp,.aspx,.jsp,.do,.action");

        return entity;
    }

    @Override
    public void validateEditor(HttpServletRequest request, DatatableRequest<Long, ProxyBean> target, Identity user,
            Errors errors, Long id, ProxyBean entity) {
        if (target.isDelete() || isImporting() || Tools.isEmpty(entity.getRemoteServer()) || Tools.isEmpty(entity.getRemoteUrl())) {
            return;
        }
        String field = ProxyTarget.invalidField(entity);
        if (field != null) {
            errors.rejectValue("errorField." + field, null, getProp().getText("components.proxy.invalid." + field));
        }
    }

    @Override
    public ProxyBean processToEntity(ProxyBean entity, ProcessItemAction action) {
        // Also check direct REST writes and the complete entity after a partial import.
        String field = ProxyTarget.invalidField(entity);
        if (field != null) {
            throwError("components.proxy.invalid." + field);
        }
        return entity;
    }

    @Override
    public void afterSave(ProxyBean entity, ProxyBean saved) {
        ProxyDB.getInstance(true);
    }

}