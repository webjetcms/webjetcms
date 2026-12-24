package sk.iway.iwcm.system.stripes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

import net.sourceforge.stripes.action.ActionBean;
import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.controller.DefaultActionBeanPropertyBinder;
import net.sourceforge.stripes.controller.ParameterName;
import net.sourceforge.stripes.util.bean.NodeEvaluation;
import net.sourceforge.stripes.util.bean.PropertyExpression;
import net.sourceforge.stripes.util.bean.PropertyExpressionEvaluation;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.tags.support.ResponseUtils;

/**
 *  XssSafeActionBeanPropertyBinder.java
 *
 *@Title        webjet4
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2009
 *@author       $Author: thaber $
 *@version      $Revision: 1.1 $
 *@created      Date: Jul 24, 2009 1:52:05 PM
 *@modified     $Date: 2009/07/30 08:56:44 $
 */
public class XssSafeActionBeanPropertyBinder extends DefaultActionBeanPropertyBinder
{
	@Override
	protected boolean isBindingAllowed(PropertyExpressionEvaluation property)
	{
		return super.isBindingAllowed(property) && !accessesIdentity(property);
	}

	@SuppressWarnings("unchecked") // Stripes exposes the property accessor as a raw type.
	private static boolean accessesIdentity(PropertyExpressionEvaluation property)
	{
		Object value = property.getBean();
		for (NodeEvaluation node = property.getRootNode(); node != null; node = node.getNext()) {
			if (node.getValueType() instanceof Class<?> type && Identity.class.isAssignableFrom(type)) return true;
			// A getter declared as UserDetails can also return the session Identity.
			if (node.getNext() != null && value != null) {
				value = node.getType().getPropertyAccessor().getValue(node, value);
				if (value instanceof Identity) return true;
			}
		}
		return false;
	}

	private static PropertyExpressionEvaluation evaluate(ActionBean bean, String field)
	{
		return new PropertyExpressionEvaluation(PropertyExpression.getExpression(field), bean);
	}

	// Stripes uses this overload for uploaded files, outside the regular parameter loop.
	@Override
	public void bind(ActionBean bean, String field, Object value) throws Exception
	{
		PropertyExpressionEvaluation property = evaluate(bean, field);
		if (isBindingAllowed(property)) property.setValue(value);
	}

	@Override
	protected void bindMissingValuesAsNull(ActionBean bean, ActionBeanContext context)
	{
		// Stripes separately clears rendered fields that were omitted from the submission.
		Map<String, String[]> submitted = context.getRequest().getParameterMap();
		for (String field : getFieldsPresentInfo(bean)) {
			if (submitted.containsKey(field)) continue;
			try {
				PropertyExpressionEvaluation property = evaluate(bean, field);
				if (isBindingAllowed(property)) property.setToNull();
			} catch (Exception ex) {
				handlePropertyBindingError(bean, new ParameterName(field), null, ex, context.getValidationErrors());
			}
		}
	}

	@Override
	protected SortedMap<ParameterName, String[]> getParameters(ActionBean actionBean)
	{
		Map<String, String[]> requestParameters = actionBean.getContext().getRequest().getParameterMap();
      SortedMap<ParameterName, String[]> parameters = new TreeMap<ParameterName,String[]>();
      String url = PathFilter.getOrigPath(actionBean.getContext().getRequest());

      boolean xssFiltering = true;

      String[] noFilteringPaths = Constants.getString("stripesXssNoFilteringPaths").split(";");

      for (String path:noFilteringPaths)
      {
      	if (url.startsWith(path))
      	{
      		xssFiltering = false;
      		break;
      	}
      }



      for (Map.Entry<String,String[]> entry : requestParameters.entrySet())
      {

      	 if (xssFiltering)
			{
				List<String> values = new ArrayList<String>();
				for (String val : entry.getValue())
				{
					values.add(ResponseUtils.filter(val));
				}
				parameters.put(new ParameterName(entry.getKey().trim()), values.toArray(new String[values.size()]));
			}
      	 else
      	 {
      		 parameters.put(new ParameterName(entry.getKey().trim()),entry.getValue());
      	 }

      }

      return parameters;
	}
}
