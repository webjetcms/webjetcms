package sk.iway.iwcm.rest;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.util.ClassUtils;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;

/**
 *  RestController.java
 *
 *@Title        webjet8
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2017
 *@author       $Author: jeeff rzapach $
 *@version      $Revision: 1.3 $
 *@created      Date: 25.1.2017 10:15:22
 *@modified     $Date: 2004/08/16 06:26:11 $
 */
public class RestController
{
	private static final Pattern IPV4_ADDRESS_FORMAT = Pattern.compile("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}");

	/**
	 * Checks the client IP against this controller's allowlist, falling back to the global list.
	 * @param request current HTTP request
	 * @return true when the client IP is allowed
	 * @throws ResponseStatusException if the client IP is missing or denied
	 */
	public boolean isIpAddressAllowed(HttpServletRequest request)
	{
		String callerIpAddress = Tools.getRemoteIP(request);

		if(Tools.isNotEmpty(callerIpAddress))
		{
			callerIpAddress = callerIpAddress.trim();
			String className = ClassUtils.getUserClass(this).getSimpleName();
			String allowedIpsString = "";
			if (!className.isEmpty()) allowedIpsString = Constants.getString("restAllowedIpAddresses-" + className);
			if (Tools.isEmpty(allowedIpsString)) allowedIpsString = Constants.getString("restAllowedIpAddresses");

			if ("*".equals(allowedIpsString)) return true;

			for (String rule : Tools.getTokens(allowedIpsString, ",")) {
				if (rule.isEmpty()) continue;
				if (callerIpAddress.equals(rule)) return true;
				// Only incomplete addresses retain the legacy text-prefix behavior.
				if (callerIpAddress.startsWith(rule) && !isCompleteIpAddress(rule)) return true;
			}
		}

		Logger.debug(RestController.class, "Not allowed access, ip: " + callerIpAddress);
		throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
	}

	private static boolean isCompleteIpAddress(String rule) {
		if (!rule.contains(":") && !IPV4_ADDRESS_FORMAT.matcher(rule).matches()) return false;

		// Check the numeric host without DNS. The exact string comparison includes any IPv6 zone.
		String host = StringUtils.substringBefore(rule, '%');
		try {
			return new URI(null, host, null, null).getHost() != null;
		} catch (URISyntaxException ex) {
			return false;
		}
	}
}
