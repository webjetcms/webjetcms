package sk.iway.iwcm.components.qa.rest;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Service;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.qa.jpa.QuestionsAnswersEntity;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.tags.support.ResponseUtils;

@Service
public class QuestionsAnswersService {

	/** Uses the first moderator's address for replies, or the default sender when none is configured. */
	public static String getReplySenderEmail(String moderatorEmail) {
		if (Tools.isEmpty(moderatorEmail)) return SendMail.getDefaultSenderEmail("qa", null);
		return SendMail.getFirstEmailAddress(moderatorEmail).trim();
	}

	/** Resolves the display name for both the reply header and signature. */
	public static String getReplySenderName(String moderatorName, String senderEmail) {
		if (Tools.isEmpty(moderatorName)) return SendMail.getDefaultSenderName("qa", senderEmail);
		return moderatorName;
	}

	/**
	 * Odosle odpoved navstevnikovi stranky
	 * @param qa
	 * @param request
	 * @return
	 */
    public boolean sendAnswerEmail(QuestionsAnswersEntity qa, HttpServletRequest request) {

        if (Tools.isEmpty(qa.getAnswerToEmail())) return true;
        String lng =  (String)request.getSession().getAttribute(Prop.SESSION_I18N_PROP_LNG);
        Prop prop = Prop.getInstance(Constants.getServletContext(), lng, false);

        try {
			String message = "<p>"+prop.getText("components.qa.add_action.answer_to_your_question") + ":<br/></p>";

			String question = qa.getQuestion().trim();
			String answer = qa.getAnswerToEmail().trim();
			String senderEmail = getReplySenderEmail(qa.getToEmail());
			if (Tools.isEmail(senderEmail) && Tools.isEmail(qa.getFromEmail()) && answer.length()>10) {
				String senderName = getReplySenderName(qa.getToName(), senderEmail);
				String sender = ResponseUtils.filter(senderName);
				String recipient = ResponseUtils.filter(qa.getFromName());

				message += "<p>" + prop.getText("components.qa.add_action.question") + ":<br/></p><p>"+question+"<br/><br/></p>";
				message += "<p>" + prop.getText("components.qa.add_action.answer") + ":<br/></p><p>"+answer+"<br/><br/></p>";

				message += "<p><br/><br/>" + prop.getText("components.qa.add_action.footer") +  " " + sender + "</p>";

				String subject = prop.getText("components.qa.add_action.answer_to_your_question");

				SendMail.send(senderName, senderEmail, qa.getFromEmail(), subject, message);

				//daj do requestu answer
				String email = "<table border=0><tr><td>"+prop.getText("components.qa.add_action.sender")+": </td><td>"+sender+" &lt;"+ResponseUtils.filter(senderEmail)+"&gt;</td></tr>";
				email += "<tr><td>"+prop.getText("components.qa.add_action.recipient")+": </td><td>"+recipient+" &lt;"+ResponseUtils.filter(qa.getFromEmail())+"&gt;</td></tr>";
				email += "<tr><td>"+prop.getText("components.qa.add_action.subject")+": </td><td>"+subject+"</td></tr>";
				email += "<tr><td>"+prop.getText("components.qa.add_action.email_body")+": </td><td>&nbsp;</td></tr>";
				email += "<tr><td colspan=2>"+Tools.replace(message, "\n", "<br>")+"</td></tr>";
				email += "</table>";

				request.setAttribute("answer", email);
			}

			return true;
		}
		catch (Exception ex)
		{
			Logger.error(QuestionsAnswersService.class, ex);
			return false;
		}
    }

	/**
	 * Ziska hodnotu poradia usporiadania pre novy zaznam
	 * @param groupName
	 * @return
	 */
	public int getNewPriority(String groupName){
		return new SimpleQuery().forInt("select max(sort_priority) from questions_answers where group_name=?"+CloudToolsForCore.getDomainIdSqlWhere(true), groupName)+10;
	}
}
