package sk.iway.iwcm.components.basket.delivery_methods.rest;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.components.basket.rest.PriceRoundingService;
import sk.iway.iwcm.components.basket.rest.EshopService;
import sk.iway.iwcm.components.basket.support.MethodDto;

/**
 * REST controller for delivery methods for order-form (public version)
 */
@RestController
public class DeliveryMethodsController {

    @GetMapping(value = {"/rest/v1/apps/eshop/modeOfTransports", "/rest/apps/eshop/modeOfTransports"}, produces = "application/json")
    public List<MethodDto> getDeliveryMethodsDtos(@RequestParam("country" )String country, HttpServletRequest request) {
        List<MethodDto> methods = EshopService.getInstance().getModeOfTransports(request, country);
        if (PriceRoundingService.isEnabled()) {
            for (MethodDto method : methods) {
                method.setPriceVat(method.getLocalPriceVat(request));
            }
        }
        return methods;
    }
}
