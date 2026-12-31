package sk.iway.iwcm;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;

import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.FileBrowserTools;
import sk.iway.iwcm.helpers.DataSanitizer;
import sk.iway.iwcm.helpers.MailHelper;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFileDataSource;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.context.ContextFilter;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;
import sk.iway.iwcm.utils.Pair;

import jakarta.activation.DataHandler;
import jakarta.activation.DataSource;
import jakarta.activation.FileDataSource;
import jakarta.mail.*;
import jakarta.mail.internet.*;
import jakarta.mail.util.ByteArrayDataSource;
import jakarta.servlet.http.HttpServletRequest;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.*;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

//import sk.iway.intranet.dms.DmsNotify;

/**
 * Sends email messages immediately or queues them for delayed delivery.
 *
 * Supports plain-text and HTML content, inline and regular attachments,
 * configurable SMTP or Amazon SES sessions, and optional audit logging.
 */
public class SendMail
{

	/**
     * Comment for <code>AUTOREPLY_DAEMON</code>
     */
    	public static final String AUTOREPLY_SUBJECT = "AUTOREPLY-";
	public static final String EMAIL_PROTECTION_SENDER_KEY = "emailProtectionSenderEmail";
	public static final String EMAIL_PROTECTION_SENDER_NAME_KEY = "emailProtectionSenderName";
	private static final Set<String> INLINE_IMAGE_ROOTS = Set.of("/images/", "/files/", "/templates/");
	private static final Pattern URL_SCHEME = Pattern.compile("[A-Za-z][A-Za-z0-9+.-]*:");
	private static final Pattern IMAGE_URL_ATTRIBUTE = Pattern.compile("(\\s(?i:src|background)\\s*=\\s*)([\"']?)([^<>]*?)\\2(?=\\s|/?>|$)");
	private static final Pattern STYLE_ATTRIBUTE = Pattern.compile("\\s(?i:style)\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s\"'<>]+)(?=[^<>]*>)");
	private static final Pattern CSS_URL = Pattern.compile("(\\b(?i:url)\\(\\s*)([\"']?)([^<>]*?)\\2(?=\\s*\\))");

	public static boolean send(String fromName, String fromEmail, String toEmail, String subject, String text)
	{
		return (send(fromName, fromEmail, toEmail, null, null, subject, text, null));
	}

	public static boolean send(String fromName, String fromEmail, String toEmail, String subject, String text, HttpServletRequest request)
	{
		String baseHref = Tools.getBaseHref(request)+"/";
		return (send(fromName, fromEmail, toEmail, null, null, null, subject, text, baseHref, null));
	}

	public static boolean send(String fromName, String fromEmail, String toEmail, String subject, String text, String attachments)
	{
		return (send(fromName, fromEmail, toEmail, null, null, subject, text, attachments));
	}

	public static boolean send(String fromName, String fromEmail, String toEmail, String ccEmail, String bccEmail, String subject, String text, String attachments)
	{
		return(send(fromName, fromEmail, toEmail, null, ccEmail, bccEmail, subject, text, null, attachments));
	}

	public static boolean send(String senderName, String senderEmail, String recipientEmail, String replyTo, String ccEmail, String bccEmail, String subject, String message, String baseHref, String attachmentsList)
	{
		return sendCapturingException(senderName, senderEmail, recipientEmail, replyTo, ccEmail, bccEmail, subject, message, baseHref, attachmentsList).first;
	}

	 public static Pair<Boolean, Exception> sendCapturingException(String senderName, String senderEmail, String recipientEmail, String replyTo, String ccEmail, String bccEmail, String subject, String message, String baseHref, String attachmentsList)
	 {
		  return sendCapturingException(senderName, senderEmail, recipientEmail, replyTo, ccEmail, bccEmail, subject, message, baseHref, attachmentsList, true);
	 }

	 public static Pair<Boolean, Exception> sendCapturingException(String senderName, String senderEmail, String recipientEmail, String replyTo, String ccEmail, String bccEmail, String subject, String message, String baseHref, String attachmentsList, boolean sendLaterWhenException)
	 {
		  return sendCapturingException(senderName, senderEmail, recipientEmail, replyTo, ccEmail, bccEmail, subject, message, baseHref, attachmentsList, sendLaterWhenException, true);
	 }

	/**
	 * Sends an email and captures any delivery exception in the result.
	 *
	 * The message can be queued for later delivery when immediate delivery fails.
	 *
	 * @param senderName sender display name
	 * @param senderEmail sender email address
	 * @param recipientEmail recipient email address or comma-separated addresses
	 * @param replyTo reply-to address, or {@code null} when no reply-to address is required
	 * @param ccEmail carbon-copy addresses, or {@code null}
	 * @param bccEmail blind-carbon-copy addresses, or {@code null}
	 * @param subject message subject
	 * @param message plain-text or HTML message body
	 * @param baseHref base URL used to resolve root-relative links in HTML content
	 * @param attachmentsList semicolon-separated path and file-name pairs, or {@code null}
	 * @param sendLaterWhenException whether to queue the message after an immediate delivery failure
	 * @param writeToAuditLog whether to record the delivery attempt in the audit log
	 * @return a pair containing the delivery result and the captured exception, if any
	 */
	public static Pair<Boolean, Exception> sendCapturingException(String senderName, String senderEmail, String recipientEmail, String replyTo, String ccEmail, String bccEmail, String subject, String message, String baseHref, String attachmentsList, boolean sendLaterWhenException, boolean writeToAuditLog) {
		MailHelper mailHelper = new MailHelper()
				.setFromName(senderName)
				.setFromEmail(senderEmail)
				.setToEmail(recipientEmail)
				.setReplyTo(replyTo)
				.setCcEmail(ccEmail)
				.setBccEmail(bccEmail)
				.setSubject(subject)
				.setMessage(message)
				.setBaseHref(baseHref)
				.setAttachments(attachmentsList)
				.setSendLaterWhenException(sendLaterWhenException)
				.setWriteToAuditLog(writeToAuditLog);

		return sendCapturingException(mailHelper);
	}

	/**
	 * Sends the email configured by the supplied helper and captures any delivery exception.
	 *
	 * Applies sender protection, link normalization, MIME attachment handling, and the
	 * configured delivery and audit behavior before sending or queuing the message.
	 *
	 * @param mailHelper email content and delivery configuration
	 * @return a pair containing the delivery result and the captured exception, if any
	 */
	public static Pair<Boolean, Exception> sendCapturingException(MailHelper mailHelper)
	{
		String senderName = mailHelper.getFromName();
		String senderEmail = mailHelper.getFromEmail();
		String recipientEmail = mailHelper.getToEmail();
		String replyTo = mailHelper.getReplyTo();
		String ccEmail = mailHelper.getCcEmail();
		String bccEmail = mailHelper.getBccEmail();
		String subject = mailHelper.getSubject();
		String message = mailHelper.getMessage();
		String baseHref = mailHelper.getBaseHref();
		String attachmentsList = mailHelper.getAttachments();
		boolean sendLaterWhenException = mailHelper.isSendLaterWhenException();
		boolean writeToAuditLog = mailHelper.isWriteToAuditLog();
		List< Pair<String, String> > headers = mailHelper.getHeaders();

		if ("false".equals(Constants.getString("useSMTPServer")) && writeToAuditLog) // mail neodosleme ale ulozime do db pre \odoslanie na inom node, okrem pripadu, ze potrebujeme odoslat chybu sposobenu pri dosiahnuti maximalenho poctu DB spojeni
		{
			Logger.debug(SendMail.class, "useSMTPServer=false -> sending later. " );
			boolean result = sendLater(senderName, senderEmail, recipientEmail, replyTo, ccEmail, bccEmail, subject, message, baseHref, null, null, attachmentsList);
			return Pair.of(result, null);
		}

		//debugMail
		if (Tools.isNotEmpty(Constants.getString("debugEmail")))
		{
			Logger.debug(SendMail.class, "debugEmail="+Constants.getString("debugEmail"));
			recipientEmail = Constants.getString("debugEmail");
		}
		//pridanie ContextPath pre admin cast (ak je nastavene)
		if (Tools.isNotEmpty(Constants.getString("contextPathAdmin")) && message.indexOf("://cms")!=-1)
		{
			message = ContextFilter.addContextPath(Constants.getString("contextPathAdmin"), message);
			subject = ContextFilter.addContextPath(Constants.getString("contextPathAdmin"), subject);
		}

		Prop prop = Prop.getInstance(Constants.getString("defaultLanguage"));

		String from = Constants.getString(EMAIL_PROTECTION_SENDER_KEY);
		String formMailFixedSenderEmail = Constants.getString("formMailFixedSenderEmail");
		boolean senderAllowed = (Tools.isEmail(from) && from.equals(senderEmail))
				|| (Tools.isEmail(formMailFixedSenderEmail) && formMailFixedSenderEmail.equals(senderEmail));

		//vynimka helpdesk@websupport.sk je kvoli Cloudu a notifikaciam na WebSupport kedy nam odmietaju emaili z noreply@webjet.eu spracovat
		if (senderAllowed == false && Tools.isEmail(from) && "helpdesk@websupport.sk".equals(recipientEmail)==false)
		{
			String oldSender = senderEmail;
			senderEmail = from;

			String defaultName = Constants.getString(EMAIL_PROTECTION_SENDER_NAME_KEY);
			if (Tools.isNotEmpty(defaultName)) {
				if (defaultName.equalsIgnoreCase("same-as-email")) {
					senderName = from;
				}
				else {
					senderName = defaultName;
				}
			}

			if (Tools.isEmpty(replyTo))
				replyTo = oldSender;
		}

		RequestBean requestBean = SetCharacterEncodingFilter.getCurrentRequestBean();
		if (requestBean != null)
		{
			if (Tools.isEmpty(baseHref)) baseHref = requestBean.getBaseHref();
		}
		if (Tools.isEmpty(baseHref)) try { baseHref = Tools.getBaseHref(null); } catch (Exception ex) {}

		//ak je <img src='xxxx' tak sa to nezobrazi v mozille
		try
		{
			int start = message.indexOf("src='");
			int end;
			while (start != -1)
			{
				end = message.indexOf("'", start+6);
				if (end > start)
				{
					message = message.substring(0, start) + "src=\"" + message.substring(start+5, end) + "\"" + message.substring(end+1);
					//Logger.println(this,message);
				}
				else
				{
					//ukonci cyklus
					break;
				}
			}
		}
		catch (Exception e)
		{
			sk.iway.iwcm.Logger.error(e);
		}

		if (baseHref!=null && baseHref.length()>8)
		{
			//uprav to z adresy http://www.interway.sk/nieco/stranka.html na http://www.interway.sk
			int i = baseHref.indexOf('/', 9);
			if (i!=-1)
			{
				baseHref = baseHref.substring(0, i);
				Logger.println(SendMail.class,"baseHref: " + baseHref);
			}
		}

		//oprav linky
		message = SendMail.createAbsolutePath(message, baseHref);

		Properties props = new Properties();
		props.put("mail.smtp.host", Constants.getString("smtpServer"));

		Session ms = getSession(props);


		try
		{
			//ak nie je zadany odosielatel, domyslime si ho
			if (Tools.isEmpty(senderEmail))
			{
				senderEmail = recipientEmail;
			}

			//uprav email formatu lubos@balat.sk,pokus@interway.sk pretoze
			//niekedy je sender rovnaky ako prijemca
			senderEmail = getFirstEmailAddress(senderEmail);
		}
		catch (Exception e)
		{
			sk.iway.iwcm.Logger.error(e);
		}

		if (subject.indexOf("WebJET restart")==-1)
		{

			//Logger.println(this,"SendMailMultipart from:"+senderName+" <"+senderEmail+"> to:"+recipientEmail);
			Logger.debug(SendMail.class,"SendMail["+Constants.getInstallName()+"]: sending email from: " + senderEmail + " to: " + recipientEmail+" subject: "+subject+"|");

			String mailLog = "email from:" + senderEmail + " to:" + recipientEmail + " subject:" + subject;
			if ("cloud".equals(Constants.getInstallName()) && !message.contains("Heslo:") && !message.contains("Password:"))
			{
				mailLog += " body:" + DataSanitizer.maskHashParameter(message);
				Logger.debug(SendMail.class, mailLog);
			}
			if (writeToAuditLog) Adminlog.add(Adminlog.TYPE_SENDMAIL, mailLog, -1, -1);
		}

		try
		{
			Message mes = new MimeMessage(ms);


			if (subject.startsWith(AUTOREPLY_SUBJECT))
			{
			    mes.setHeader("X-Autoreply",AUTOREPLY_SUBJECT);
			}

			if (headers != null && headers.size() > 0)
			{
				for (Pair<String, String> header : headers)
				{
					mes.setHeader(header.getFirst(), header.getSecond());
				}
			}

			if (Tools.isNotEmpty(senderEmail))
			{
				mes.setFrom(new InternetAddress(senderEmail, senderName, SetCharacterEncodingFilter.getEncoding()));
			}
			else
			{
				mes.setFrom(new InternetAddress("bez.emailu@interway.sk"));
			}

			//mes.setFrom(new InternetAddress(senderEmail, DB.internationalToEnglish(senderName)));
			mes.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientEmail, false));
			try
			{
				if (replyTo != null && replyTo.indexOf('@') != -1)
				{
					InternetAddress[] rt = new InternetAddress[1];
					replyTo = getFirstEmailAddress(replyTo);
					rt[0] = new InternetAddress(DB.internationalToEnglish(replyTo));
					mes.setReplyTo(rt);
				}
				if (ccEmail != null && ccEmail.indexOf('@')!=-1)
				{
					InternetAddress[] ccAddrs = InternetAddress.parse(ccEmail, false);
					mes.setRecipients(Message.RecipientType.CC, ccAddrs);
				}
				if (bccEmail != null && bccEmail.indexOf('@')!=-1)
				{
					InternetAddress[] bccAddrs = InternetAddress.parse(bccEmail, false);
					mes.setRecipients(Message.RecipientType.BCC, bccAddrs);
				}
			}
			catch (Exception ex)
			{
				sk.iway.iwcm.Logger.error(ex);
			}

			String emailEncoding = Constants.getString("emailEncoding");
			if (Tools.isEmpty(emailEncoding))
			{
				emailEncoding = SetCharacterEncodingFilter.getEncoding();
			}

			mes.setSubject(MimeUtility.encodeText(subject, emailEncoding, null));
			mes.setSentDate(new java.util.Date());

			if (recipientEmail != null && recipientEmail.contains("@mailsac.com")) {
				//for mailsac.com testing we need to add subject and reply-to to emai body for easier testing
				//add subject to body for mailsac because it does not show subject in email list
				if (isHtmlContent(message)) message = "<div class='subject'>" + subject + "</div>\n\n" + message;
				else message = "Subject: " + subject + "\n\n" + message;

				//add original email to body also, because it will not show replyTo header
				if (Tools.isNotEmpty(replyTo)) {
					if (isHtmlContent(message)) message = "<div class='reply-to'>" + replyTo + " &lt;" + replyTo + "&gt;</div>\n\n" + message;
					else message = "Reply-To: " + replyTo + "\n\n" + message;
				}

				//change element A to DIV.link with ID set to original href
				if (isHtmlContent(message)) {
					message = Tools.replace(message, "<a href=", "<div class='link' id=");
					message = Tools.replace(message, "</a>", "</div>");

					//failsafe
					message = Tools.replace(message, "<a ", "<div class='link' ");
					message = Tools.replace(message, "href=", "id=");
				}

				//wrap message to selector - we need it for better parsing
				if (isHtmlContent(message) == false) message = Tools.replace(message, "\n", "\n<br>");
				message = "<div class='email-body'>" + message + "</div>";
			}

			if (isHtmlContent(message) || Tools.isNotEmpty(attachmentsList))
			{
				Multipart mpart = new MimeMultipart("mixed");
				Multipart attachments = new MimeMultipart();
				Multipart related = new MimeMultipart();
				message = putInlineAttachments(attachments, related, message, baseHref);

				boolean attachFiles = true;
				String serverPath;
				String fileName;
				StringTokenizer st = null;
				long size = 0;
				if (Tools.isNotEmpty(attachmentsList))   //skontroluj normalne attachmenty
				{
					st = new StringTokenizer(attachmentsList, ";");

					IwcmFile file = null;
					while (st.hasMoreTokens() && attachFiles)   //zisti velkosti priloh
					{
						serverPath = st.nextToken();
						if (st.hasMoreTokens())
						{
							file = IwcmFile.fromVirtualPath(serverPath);
							//try absolute path otherwise
							if (!file.exists()) file = new IwcmFile(serverPath);

							size += file.length();
							if (size > Constants.getLong("maxSizeOfAttachments"))
							{
								attachFiles = false;   //ak je velkost prilohy vacsia ako stanovena hranica, prilohy k mailu nepripojim
							}
						}

					}
				}
				if (!attachFiles)
				{
					message += prop.getText("email.too_large_attachments");
				}

				// create wrap if we have related attachments - images in html
				if (related.getCount() > 0)
				{
					Logger.println(SendMail.class, "mam nejake related, posielam");
					putMessagePart(mpart, message, related);
				} else
				{
					putMessagePart(mpart, message, null);
				}
				for (int i = 0; i < attachments.getCount(); i++)
				{
					mpart.addBodyPart(attachments.getBodyPart(i));
				}
				//nahod normalne attachmenty
				if (Tools.isNotEmpty(attachmentsList))
				{
					if (attachFiles)
					{
						st = new StringTokenizer(attachmentsList, ";");
						while (st.hasMoreTokens())
						{
							serverPath = st.nextToken();
							if (st.hasMoreTokens())
							{
								fileName = st.nextToken();
								SendMail.attFile(serverPath, fileName, mpart);
							}
						}
					}
				}

				mes.setContent(mpart);
			}
			else
			{
				//je to plain text email
				mes.setContent(message, "text/plain; charset="+emailEncoding);
			}

			try
			{
				boolean savedToFile = sendMessage(mes);
				Logger.debug(SendMail.class, savedToFile ? "email saved as EML" : "email sent");
				return Pair.of(true, null);
			}
			catch (Exception ex)
			{
				if (subject.indexOf("WebJET restart")==-1)
				{
					sk.iway.iwcm.Logger.error(ex);
					Adminlog.add(Adminlog.TYPE_SENDMAIL, "ERROR sending email (from: "+senderEmail+", to: "+recipientEmail+", cc: "+ccEmail+", bcc: "+bccEmail+", subject: "+subject+") ex:"+ex.getMessage()+"\n\n"+Logger.getStackTrace(ex), -1, -1);
					if (sendLaterWhenException) //mail ulozim pre neskorsie poslanie
					{
						Logger.debug(SendMail.class, "sendLaterWhenException=true -> sending later." );
						sendLater(senderName, senderEmail, recipientEmail, replyTo, ccEmail, bccEmail, subject, message, baseHref, null, null, attachmentsList);
					}
				}
				return Pair.of(false, ex);
			}
		}
		catch (Exception e)
		{
			if (subject.indexOf("WebJET restart")==-1)
			{
				sk.iway.iwcm.Logger.error(e);
                Adminlog.add(Adminlog.TYPE_SENDMAIL, "ERROR sending email (from: "+senderEmail+", to: "+recipientEmail+", cc: "+ccEmail+", bcc: "+bccEmail+", subject: "+subject+") ex:"+e.getMessage()+"\n\n"+Logger.getStackTrace(e), -1, -1);
			}
			return Pair.of(false, e);
		}
	}

	/**
	 * Delivers an already composed message through SMTP or saves it as an EML file.
	 *
	 * @param message message to deliver
	 * @return {@code true} when saved as EML, {@code false} when sent through SMTP
	 * @throws IOException when the EML path is missing or the file cannot be written
	 * @throws MessagingException when the message cannot be sent or serialized
	 */
	public static boolean sendMessage(Message message) throws IOException, MessagingException {
		if (Constants.getBoolean("sendMailSaveEmail")) {
			saveEmailToFile(message);
			return true;
		}

		Transport.send(message);
		return false;
	}

	private static void saveEmailToFile(Message mes) throws IOException, MessagingException {
		String sendMailSaveEmailPath = Constants.getString("sendMailSaveEmailPath", "");
		if (Tools.isEmpty(sendMailSaveEmailPath)) {
			throw new IOException("sendMailSaveEmailPath is not configured");
		}

		String realPath = Tools.getRealPath(sendMailSaveEmailPath);
		if (Tools.isEmpty(realPath)) {
			throw new IOException("sendMailSaveEmailPath cannot be resolved: " + sendMailSaveEmailPath);
		}

		Path directory = Files.createDirectories(Path.of(realPath));
		Path file = Files.createTempFile(directory, System.currentTimeMillis() + "-", ".eml");
		try (OutputStream output = Files.newOutputStream(file)) {
			mes.writeTo(output);
		} catch (IOException | MessagingException e) {
			try {
				Files.deleteIfExists(file);
			} catch (IOException cleanupFailure) {
				e.addSuppressed(cleanupFailure);
			}
			throw e;
		}

		Logger.debug(SendMail.class, "Email saved as EML to " + file);
	}

	public static boolean sendLater(String senderName, String senderEmail, String recipientEmail, String replyTo, String ccEmail, String bccEmail, String subject, String message, String baseHref, String date, String time)
	{
		return sendLater(senderName, senderEmail, recipientEmail, replyTo, ccEmail, bccEmail, subject, message, baseHref, date, time,null);
	}

	/**
	 * Queues an email for delayed delivery.
	 *
	 * @param senderName sender display name
	 * @param senderEmail sender email address
	 * @param recipientEmail recipient email address or comma-separated addresses
	 * @param replyTo reply-to address, or {@code null}
	 * @param ccEmail carbon-copy addresses, or {@code null}
	 * @param bccEmail blind-carbon-copy addresses, or {@code null}
	 * @param subject message subject
	 * @param message plain-text or HTML message body
	 * @param baseHref base URL used to resolve root-relative links
	 * @param date scheduled delivery date, or {@code null} for no explicit schedule
	 * @param time scheduled delivery time, or {@code null} for no explicit schedule
	 * @param attachments semicolon-separated path and file-name pairs, or {@code null}
	 * @return {@code true} when the email was queued, or {@code false} when the database operation failed
	 */
	public static boolean sendLater(String senderName, String senderEmail, String recipientEmail, String replyTo, String ccEmail, String bccEmail, String subject, String message, String baseHref, String date, String time, String attachments)
	{
		//pridanie ContextPath pre admin cast (ak je nastavene)
		if (Tools.isNotEmpty(Constants.getString("contextPathAdmin")) && message.indexOf("://cms")!=-1)
		{
			message = ContextFilter.addContextPath(Constants.getString("contextPathAdmin"), message);
			subject = ContextFilter.addContextPath(Constants.getString("contextPathAdmin"), subject);
		}

		//uloz si parametre do DB a posli to v stanovenom case
		try
		{
			Connection db_conn = DBPool.getConnection();
			try
			{
				PreparedStatement ps = db_conn.prepareStatement("INSERT INTO emails (recipient_email, recipient_name, sender_name, sender_email, subject, url, attachments, retry, sent_date, created_by_user_id, create_date, send_at, message, reply_to, cc_email, bcc_email, domain_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
				try
				{
					int counter = 1;
					ps.setString(counter++, recipientEmail);
					ps.setString(counter++, recipientEmail);
					ps.setString(counter++, senderName);
					ps.setString(counter++, senderEmail);
					ps.setString(counter++, subject);
					ps.setString(counter++, (baseHref == null) ? "" : baseHref);
					if (Tools.isEmpty(attachments))
					{
						ps.setString(counter++, null);
					}
					else
					{
						ps.setString(counter++, attachments);
					}
					ps.setInt(counter++, 0);
					ps.setNull(counter++, Types.TIMESTAMP);
					ps.setInt(counter++, -1);
					ps.setTimestamp(counter++, new Timestamp(Tools.getNow()));
					if (Tools.isNotEmpty(date) && Tools.isNotEmpty(time))
					{
						ps.setTimestamp(counter++, new Timestamp(DB.getTimestamp(date, time)));
					}
					else
					{
						ps.setNull(counter++, Types.TIMESTAMP);
					}
					DB.setClob(ps, counter++, message);
					ps.setString(counter++, replyTo);
					ps.setString(counter++, ccEmail);
					ps.setString(counter++, bccEmail);
					ps.setInt(counter, CloudToolsForCore.getDomainId());
					ps.execute();
				}
				finally { ps.close(); }
			}
			finally { db_conn.close(); }
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
			Adminlog.add(Adminlog.TYPE_SENDMAIL, "ERROR sending email later ex:"+ex.getMessage(), -1, -1);
			return false;
		}

		return(true);
	}

	/**
	 * Extracts unique inline image and background references from HTML content.
	 *
	 * @param htmlCode HTML content to inspect
	 * @return referenced source values in first-seen order, or an empty list when none are found
	 */
	public static List<String> getInlineAttachments(String htmlCode)
	{
		if (Tools.isEmpty(htmlCode)) return new ArrayList<>();

		Set<String> attachments = new LinkedHashSet<>();
		for (Element element : Jsoup.parse(htmlCode).select("img[src], [background]"))
		{
			if ("img".equals(element.normalName()) && Tools.isNotEmpty(element.attr("src")))
				attachments.add(element.attr("src"));

			if (Tools.isNotEmpty(element.attr("background")))
				attachments.add(element.attr("background"));
		}
		return new ArrayList<>(attachments);
	}

	/**
	 * Adds eligible images to the related MIME content and rewrites their message references.
	 *
	 * Images excluded by configuration or domain whitelisting remain external URLs.
	 *
	 * @param atts attachment container retained for compatibility with the legacy API
	 * @param related MIME container that receives inline image parts
	 * @param message message body whose image references are processed
	 * @param baseHref base URL used to resolve relative image references
	 * @return message body with embedded image references replaced by content IDs
	 * @throws Exception retained by the legacy signature; processing failures are logged internally
	 */
	static String putInlineAttachments(Multipart atts, Multipart related, String message, String baseHref) throws Exception
	{
		String rt = message;
		try
		{
			List<String> att = getInlineAttachments(message);

			Iterator<String> iter = att.iterator();
			String url;
			IwcmFile f;
			boolean dmailDisableInlineImages = Constants.getBoolean("dmailDisableInlineImages");
			String trackGif = Constants.getString("dmailTrackopenGif");
			Set<String> downloadDomains = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
			Collections.addAll(downloadDomains, Constants.getArray("dmailAllowedImageDownloadDomains"));
			for (String domain : Constants.getArray("dmailWhitelistImageDomains")) downloadDomains.remove(domain);
			int remaining = (int) Math.min(Constants.getLong("maxSizeOfAttachments"), Integer.MAX_VALUE - 1);
			while (iter.hasNext())
			{
				url = iter.next();
				if (url.startsWith("//")) continue;
				boolean absolute = URL_SCHEME.matcher(url).lookingAt();
				boolean inline = !dmailDisableInlineImages && (Tools.isEmpty(trackGif) || !url.contains(trackGif));
				DataSource source = null;
				byte[] downloaded = null;
				int slash = url.indexOf('/', 1);
				String root = slash < 0 ? "" : url.substring(0, slash + 1);
				if (inline && INLINE_IMAGE_ROOTS.contains(root))
				{
					//ak mame multidomain fixni cesty
					String localUrl = url;
					try
					{
						if (Tools.isNotEmpty(baseHref))
						{
							String domain = URI.create(baseHref).getHost();
							localUrl = MultiDomainFilter.rewriteUrlToLocal(url, MultiDomainFilter.getDomainAlias(domain));
							Logger.debug(SendMail.class, "Trying to fix multidomain: url="+url+" local="+localUrl+" domain="+domain+" basehref="+baseHref);
						}
					}
					catch (Exception ex)
					{
						sk.iway.iwcm.Logger.error(ex);
					}

					f = getInlineImageFile(localUrl, root);

					if (f != null && IwcmFsDB.useDBStorage(localUrl) && f.exists())
					{
						File tempFile = new File(IwcmFsDB.getTempFilePath(f.getPath()));
						if (tempFile.exists()==false || tempFile.lastModified() > f.lastModified())
						{
							IwcmFsDB.writeFileToDisk(new File(f.getPath()), tempFile);
						}
					}

					if (f != null && f.exists() && f.canRead() && f.isFile())
					{
						Logger.println(SendMail.class,"ATT file: " + url + " path="+f.getAbsolutePath());
						if (f.isS3())
						{
							source = new IwcmFileDataSource(f);
						}
						else if (IwcmFsDB.useDBStorage(url))
						{
							source = new FileDataSource(new File(IwcmFsDB.getTempFilePath(f.getPath())));
						}
						else
						{
							source = new FileDataSource(new File(f.getAbsolutePath()));
						}
					}
				}
				else if (inline && !downloadDomains.isEmpty() && remaining > 0
						&& (absolute || ("/thumb/".equals(root) && Tools.isNotEmpty(baseHref))))
				{
					downloaded = downloadInlineImage(absolute ? url : baseHref + url, downloadDomains, remaining);
					if (downloaded != null)
					{
						String name = onlyFile(url);
						ByteArrayDataSource image = new ByteArrayDataSource(downloaded, URLConnection.guessContentTypeFromName(name));
						image.setName(name);
						source = image;
					}
				}

				if (source == null || !isInlineImage(source))
				{
					if (!absolute && Tools.isNotEmpty(baseHref))
					{
						String prefix = baseHref + (url.startsWith("/") ? "" : "/");
						rt = replaceImageUrl(rt, url, raw -> prefix + raw);
					}
				}
				else
				{
					String hash = String.valueOf(url.hashCode());
					Logger.println(SendMail.class,"hash: " + hash);
					String updated = replaceImageUrl(rt, url, raw -> "cid:WebJET." + hash);
					if (!updated.equals(rt))
					{
						rt = updated;

						MimeBodyPart at = new MimeBodyPart();
						at.setDataHandler(new DataHandler(source));
						String onlyFile = onlyFile(url);
						if (onlyFile!=null && onlyFile.toLowerCase().endsWith(".png"))
						{
							//toto linux server niekedy nepozna
							at.setHeader("Content-Type", "image/png; name="+onlyFile);
						}

						at.setHeader("Content-ID", "<WebJET." + hash + ">");
						at.setHeader("Content-Disposition", "inline;\n filename=\""+onlyFile+"\"");
						related.addBodyPart(at);
						if (downloaded != null) remaining -= downloaded.length;
						Logger.println(SendMail.class,"pridane");
					}
				}
			}
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		finally
		{

		}
		return rt;
	}

	/** Compare decoded URLs but preserve each attribute's original encoding when adding the domain. */
	private static String replaceImageUrl(String message, String url, UnaryOperator<String> replacement)
	{
		Function<MatchResult, String> replace = match -> {
			String raw = match.group(3);
			String decoded = raw.contains("&") ? Parser.unescapeEntities(raw, true) : raw;
			if (!url.equals(decoded)) return "$0";
			return "$1$2" + Matcher.quoteReplacement(replacement.apply(raw)) + "$2";
		};
		String updated = IMAGE_URL_ATTRIBUTE.matcher(message).replaceAll(replace);
		return STYLE_ATTRIBUTE.matcher(updated).replaceAll(style ->
			Matcher.quoteReplacement(CSS_URL.matcher(style.group()).replaceAll(replace)));
	}

	/** Check the resolved file as well as the URL, including symlinks and encoded paths. */
	private static IwcmFile getInlineImageFile(String url, String root)
	{
		try
		{
			String path = URI.create(url.replace(" ", "%20")).getPath();
			if (!path.startsWith(root)) return null;
			if (path.contains("\\") || path.contains("//") || path.chars().anyMatch(Character::isISOControl)
					|| FileBrowserTools.hasForbiddenSymbol(path) || !FileTools.isImage(path)) return null;

			File directory = new File(Tools.getRealPath(root)).getCanonicalFile();
			File image = new File(Tools.getRealPath(path)).getCanonicalFile();
			if (image.toPath().startsWith(directory.toPath()) && FileTools.isImage(image.getName())) return new IwcmFile(image);
		}
		catch (IOException | IllegalArgumentException ex)
		{
			Logger.debug(SendMail.class, "Invalid inline image path");
		}
		return null;
	}

	/** Check the public domain before applying the administrator's local routing rules. */
	private static byte[] downloadInlineImage(String url, Set<String> domains, int remaining)
	{
		HttpURLConnection connection = null;
		try
		{
			URI original = URI.create(url.replace(" ", "%20"));
			if (!isHttpUrl(original) || !domains.contains(original.getHost()) || !FileTools.isImage(original.getPath())) return null;
			URI target = URI.create(Tools.natUrl(original.toString()));
			if (!isHttpUrl(target)) return null;

			connection = (HttpURLConnection) target.toURL().openConnection();
			connection.setInstanceFollowRedirects(false);
			connection.setConnectTimeout(5000);
			connection.setReadTimeout(5000);
			if (connection.getResponseCode() != HttpURLConnection.HTTP_OK || connection.getContentLengthLong() > remaining) return null;
			try (InputStream input = connection.getInputStream())
			{
				byte[] data = input.readNBytes(remaining + 1);
				return data.length <= remaining ? data : null;
			}
		}
		catch (IOException | IllegalArgumentException ex)
		{
			Logger.debug(SendMail.class, "Could not download inline image");
			return null;
		}
		finally
		{
			if (connection != null) connection.disconnect();
		}
	}

	private static boolean isHttpUrl(URI uri)
	{
		return uri.getHost() != null && uri.getUserInfo() == null
				&& ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
	}

	/** Verify the image header against the extension without decoding the full bitmap. */
	private static boolean isInlineImage(DataSource source)
	{
		Iterator<ImageReader> readers = ImageIO.getImageReadersBySuffix(FileTools.getFileExtension(source.getName()));
		if (!readers.hasNext()) return false;
		ImageReader reader = readers.next();
		try (InputStream stream = source.getInputStream(); MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(stream))
		{
			if (!reader.getOriginatingProvider().canDecodeInput(input)) return false;
			reader.setInput(input, true, true);
			return reader.getWidth(0) > 0 && reader.getHeight(0) > 0;
		}
		catch (IOException | IllegalArgumentException ex)
		{
			return false;
		}
		finally
		{
			reader.dispose();
		}
	}

	/**
	 * Adds alternative plain-text and HTML representations of a message to a MIME container.
	 *
	 * Related MIME parts are wrapped with the HTML representation when present.
	 *
	 * @param mp target MIME container
	 * @param message plain-text or HTML message body
	 * @param related related MIME parts, or {@code null} when the message has none
	 * @throws MessagingException if the MIME content cannot be created or added
	 */
	private static void putMessagePart(Multipart mp, String message, Multipart related) throws MessagingException
	{
		MimeMultipart content = new MimeMultipart("alternative");
		String txtVersion = isHtmlContent(message) ? sk.iway.Html2Text.html2text(message) : message;

		String emailEncoding = Constants.getString("emailEncoding");
		if (Tools.isEmpty(emailEncoding))
		{
			emailEncoding = SetCharacterEncodingFilter.getEncoding();
		}

		if (txtVersion != null && txtVersion.length() > 3)
		{
			MimeBodyPart text = new MimeBodyPart();

			txtVersion = Tools.replace(txtVersion, "&lt;", "<");
			txtVersion = Tools.replace(txtVersion, "&gt;", ">");

			//outlook maze nove riadky, fixuje sa to pridanim 2 medzier na kazdy novy riadok
			//http://www.masternewmedia.org/newsletter_publishing/newsletter_formatting/remove_line_breaks_issue_Microsoft_Outlook_2003_when_publishing_text_newsletters_20051217.htm
			txtVersion = Tools.replace(txtVersion, "\r", "");
			txtVersion = Tools.replace(txtVersion, "\n", "\n  ");
			if (txtVersion.startsWith("  ")==false) txtVersion = "  "+txtVersion;

			text.setText(txtVersion, emailEncoding);
			text.setHeader("MIME-Version", "1.0");
			text.setHeader("Content-Type", "text/plain; charset="+emailEncoding);
			//text.setContent(message, "text/plain; charset=windows-1250");
			//mp.addBodyPart(text);
			content.addBodyPart(text);
		}
		if (message != null) {
			String det = message.toLowerCase();
			if (isHtmlContent(det))
			{
				if (det.indexOf("<html")==-1)
				{
					message = "<html><body>" + message + "</body></html>";
				}

				if (related != null && related.getCount() > 0)
				{
					Multipart rela = new MimeMultipart("related");
					MimeBodyPart html = new MimeBodyPart();
					html.setContent(message, "text/html; charset="+emailEncoding);
					html.setHeader("MIME-Version", "1.0");
					html.setHeader("Content-Type", "text/html; charset="+emailEncoding);
					rela.addBodyPart(html);
					for (int i = 0; i < related.getCount(); i++)
					{
						rela.addBodyPart(related.getBodyPart(i));
					}
					MimeBodyPart wrap = new MimeBodyPart();
					wrap.setContent(rela);
					content.addBodyPart(wrap);
				}
				else
				{
					MimeBodyPart html = new MimeBodyPart();
					html.setContent(message, "text/html; charset="+emailEncoding);
					html.setHeader("MIME-Version", "1.0");
					html.setHeader("Content-Type", "text/html; charset="+emailEncoding);
					//mp.addBodyPart(html);
					content.addBodyPart(html);
				}
			}
		}
		//mp.setContent(content);
		//mp.addBodyPart(content);
		MimeBodyPart wrap = new MimeBodyPart();
		wrap.setContent(content);
		// HERE'S THE KEY
		mp.addBodyPart(wrap);
	}

	/**
	 * Checks whether text contains one of the supported common HTML tags.
	 *
	 * @param html text to inspect
	 * @return {@code true} when the text appears to contain HTML content
	 */
	public static boolean isHtmlContent(String html)
	{
		if (Tools.isNotEmpty(html)) {
			String htmlLC = html.toLowerCase();
			if (htmlLC.indexOf("<br")!=-1) return true;
			if (htmlLC.indexOf("<div>")!=-1) return true;
			if (htmlLC.indexOf("</p>")!=-1) return true;
			if (htmlLC.indexOf("</h")!=-1) return true;
			if (htmlLC.indexOf("</a>")!=-1) return true;
			if (htmlLC.indexOf("<img ")!=-1) return true;
			if (htmlLC.indexOf("</b>")!=-1) return true;
			if (htmlLC.indexOf("</strong>")!=-1) return true;
			if (htmlLC.indexOf("</ul>")!=-1) return true;
			if (htmlLC.indexOf("</ol>")!=-1) return true;
			if (htmlLC.indexOf("</td>")!=-1) return true;
		}

		return false;
	}

	/**
	 * Extracts and sanitizes a file name from a path or URL.
	 *
	 * Query parameters are removed before the value is decoded and normalized.
	 *
	 * @param f path or URL containing the file name
	 * @return sanitized file name without its parent path
	 */
	private static String onlyFile(String f)
	{
		try
		{
			//odstran image?v=aaaa z URL
			int questionMark = f.indexOf("?");
			if (questionMark > 0)
			{
				f = f.substring(0, questionMark);
			}

			f = java.net.URLDecoder.decode(f, SetCharacterEncodingFilter.getEncoding());
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		f = f.replace('\\', '/');
		int pos = f.lastIndexOf('/');
		if (pos == -1)
		{
			return(DocTools.removeChars(f));
		}
		return(DocTools.removeChars(f.substring(pos + 1)));
	}


	/**
	 * Adds a readable non-DMS local file to a MIME message as an attachment.
	 *
	 * Missing files and attachment failures do not interrupt message construction.
	 *
	 * @param serverPath virtual or absolute path to the attachment
	 * @param fileName file name to expose in the email, or an empty value to use the source name
	 * @param mp target MIME container
	 */
	public static void attFile(String serverPath, String fileName, Multipart mp)
	{
		if (serverPath.contains("dms")){
            //toto nemoze byt povolene, pretoze to nepojde na WJ kde nie su DMS triedy, treba prerobit na reflectin DmsNotify.attDmsFile(fileName,mp);
		}
		else
		{
			Logger.println(SendMail.class,"attaching: "+serverPath+" fileName="+fileName);
			try
			{
				IwcmFile file = IwcmFile.fromVirtualPath(serverPath);
				//try absolute path otherwise
				if (!file.exists()) file = new IwcmFile(serverPath);

				if (file.exists())
				{
					MimeBodyPart mbp2 = new MimeBodyPart();

					FileDataSource fds = null;

					if (file.isS3())
					{
						fds = new IwcmFileDataSource(file);
					}
					else if (IwcmFsDB.useDBStorage(IwcmFsDB.getVirtualPath(file.getAbsolutePath())))
					{
						IwcmFsDB.writeFileToDisk(new File(file.getAbsolutePath()),new File(IwcmFsDB.getTempFilePath(file.getAbsolutePath())));
						fds=new FileDataSource(IwcmFsDB.getTempFilePath(file.getAbsolutePath()));
					}
					else
					{
						fds=new FileDataSource(file.getAbsolutePath());
					}

					String mimeType = Constants.getServletContext().getMimeType(file.getName().toLowerCase());
					if (Tools.isEmpty(mimeType)) mimeType = "application/octet-stream";

					mbp2.setDataHandler(new DataHandler(fds));
					mbp2.setHeader("Content-Type", mimeType);
					String emailEncoding = Constants.getString("emailEncoding");
					if (Tools.isEmpty(emailEncoding))
						emailEncoding = SetCharacterEncodingFilter.getEncoding();
					mbp2.setFileName(MimeUtility.encodeText(Tools.isNotEmpty(fileName) ? fileName : file.getName(), emailEncoding, null));

					mp.addBodyPart(mbp2);

					Logger.println(SendMail.class,"done");
				}
			}
			catch (Exception ex)
			{
				sk.iway.iwcm.Logger.error(ex);
			}
		}

	}

	/**
	 * Resolves the configured email encoding with a fallback to the server encoding.
	 *
	 * @return encoding name used for email content
	 */
	public String getEncoding()
	{
		String emailEncoding = Constants.getString("emailEncoding");
		if (Tools.isEmpty(emailEncoding))
		{
			emailEncoding = SetCharacterEncodingFilter.getEncoding();
		}
		return emailEncoding;
	}

	/**
	 * Converts root-relative links and form actions in HTML content to absolute URLs.
	 *
	 * @param htmlCode HTML content to update
	 * @param basePath absolute base URL without a trailing slash, or {@code null} to leave the content unchanged
	 * @return HTML content with supported root-relative references expanded
	 */
	public static String createAbsolutePath(String htmlCode, String basePath)
	{
		if (basePath == null)
		{
			return(htmlCode);
		}

		//Logger.println(this,"replace: " + htmlCode);

		//ak je tam uz base path, tak ju zrus, inak tam bude 2x
		//htmlCode = Tools.replace(htmlCode, basePath, "");
		//htmlCode = Tools.replace(htmlCode, "url(images/", "url("+basePath+"/images/");
		//htmlCode = Tools.replace(htmlCode, "url(/images/", "url("+basePath+"/images/");
		//htmlCode = Tools.replace(htmlCode, "\"/images/", "\""+basePath+"/images/");
		//htmlCode = Tools.replace(htmlCode, "\"/files/", "\""+basePath+"/files/");
		//htmlCode = Tools.replace(htmlCode, "\"/css/", "\""+basePath+"/css/");
		//htmlCode = Tools.replace(htmlCode, "/showdoc.do", "\""+basePath+"/showdoc.do");
		htmlCode = Tools.replace(htmlCode, "href=\"/", "href=\"" + basePath + "/");
		htmlCode = Tools.replace(htmlCode, "href='/", "href='" + basePath + "/");
		htmlCode = Tools.replace(htmlCode, "action=\"/", "action=\"" + basePath + "/");
		htmlCode = Tools.replace(htmlCode, "action='/", "action='" + basePath + "/");

		//replace URL v texte
		htmlCode = Tools.replace(htmlCode, "target=\"_blank\">/", "target=\"_blank\">"+basePath+"/");

		//Logger.println(this,"-------replaced: " + htmlCode);

		return(htmlCode);
	}

	public static String createAbsolutePath(String htmlCode, HttpServletRequest request)
	{
		String basePath = Tools.getBaseHref(request);
		return(createAbsolutePath(htmlCode, basePath));
	}

	/**
	 * Creates a mail session using the configured SMTP or Amazon SES settings.
	 *
	 * A copy of the supplied application-local properties is enriched with transport,
	 * timeout, security, and authentication settings. Each call creates a new session.
	 *
	 * @param props application-local base mail properties, left unchanged
	 * @return configured mail session
	 */
	public static Session getSession(Properties props)
	{
		props = (Properties) props.clone();
		if (Constants.getBoolean("useAmazonSES")==false) {
			String port = "25";
			if (Tools.isNotEmpty(Constants.getString("smtpPort")))
			{
				props.setProperty("mail.smtp.port", Constants.getString("smtpPort"));
				port=Constants.getString("smtpPort");
			}
			else
			{
				props.setProperty("mail.smtp.port", port);
			}

			int smtpConnectionTimeoutMillis = Constants.getInt("smtpConnectionTimeoutMillis");
			if(smtpConnectionTimeoutMillis > 0)
			{
				props.put("mail.smtp.connectiontimeout", smtpConnectionTimeoutMillis);
			}

			if (Constants.getBoolean("smtpUseSSL"))
			{
				props.put("mail.smtp.socketFactory.port", port);
				props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
				props.put("mail.smtp.ssl.checkserveridentity", true);
				props.put("mail.smtp.socketFactory.fallback", "false");
			}
			// office365 (ak je port 587, smtpUseTLS musi byt true)
			else if(Constants.getBoolean("smtpUseTLS"))
			{
				props.put("mail.smtp.starttls.enable", "true");
				String smtpTLSVersion = Constants.getString("smtpTLSVersion");
				if (Tools.isNotEmpty(smtpTLSVersion)) props.put("mail.smtp.ssl.protocols", smtpTLSVersion);
			}
		}

		Session ms;
		if (Tools.isNotEmpty(Constants.getString("smtpUser")) &&  Tools.isNotEmpty(Constants.getString("smtpPassword")))
		{
			final class WJAuthenticator extends jakarta.mail.Authenticator
			{
				private final PasswordAuthentication authentication;

				public WJAuthenticator()
				{

					String username = Constants.getString("smtpUser");
					String password = Constants.getString("smtpPassword");
					authentication = new PasswordAuthentication(username, password);
				}

				@Override
				protected PasswordAuthentication getPasswordAuthentication()
				{
					return authentication;
				}
			}
			props.setProperty("mail.smtp.auth", "true");

            String smtpMechanism = Constants.getString("smtpAuthMechanism");
            if (Tools.isNotEmpty(smtpMechanism)) {
				//you can set mechanisms default "LOGIN PLAIN DIGEST-MD5 NTLM", but if you want to force only one, e.g. "NTLM", set only that
                props.put("mail.smtp.auth.mechanisms", smtpMechanism);
            }

			//ziskanie getDefaultInstance nam na Exchange vracalo chybu INFO: java.lang.SecurityException: Access to default session denied
			ms = Session.getInstance(props, new WJAuthenticator());
		}
		else if (Constants.getBoolean("useAmazonSES")
					&&  Tools.isNotEmpty(Constants.getString("amazonAccessKey"))
					&&  Tools.isNotEmpty(Constants.getString("amazonSecretKey"))) {
					props.put("mail.aws.user", Constants.getString("amazonAccessKey"));
					props.put("mail.aws.password", Constants.getString("amazonSecretKey"));

					if(Tools.isNotEmpty(Constants.getString("amazonEmailServiceHost"))) props.put("mail.aws.host", Constants.getString("amazonEmailServiceHost"));

					ms = Session.getInstance(props,null);
		} else {
			ms = Session.getInstance(props,null);
		}
		return ms;
	}

	/**
	 * Selects the first address from a comma-separated email address value.
	 *
	 * @param email email address or comma-separated addresses
	 * @return the first address, or the original value when no comma is present
	 */
	public static String getFirstEmailAddress(String email) {
		int i = email.indexOf(',');
		if (i!=-1)
		{
			email = email.substring(0, i);
		}
		return email;
	}

	/**
	 * Resolves a default sender name from module, global, fallback, and request-domain values.
	 *
	 * @param module module prefix used for the {@code DefaultSenderName} configuration key
	 * @param fallbackName value to use when neither module nor global configuration is defined
	 * @return resolved sender name, which may be {@code null} or empty when no source provides a value
	 */
	public static String getDefaultSenderName(String module, String fallbackName) {
		String senderName = Constants.getStringExecuteMacro(module + "DefaultSenderName");
		if (Tools.isEmpty(senderName)) senderName = Constants.getStringExecuteMacro("defaultSenderName");
		if (Tools.isEmpty(senderName)) {
			senderName = fallbackName;
		}
		if (Tools.isEmpty(senderName)) {
			RequestBean rb = SetCharacterEncodingFilter.getCurrentRequestBean();
			if (rb != null) {
				senderName = rb.getDomain().replace("https://", "").replace("http://", "").replace("www.", "");
			}
		}
		return senderName;
	}

	/**
	 * Resolves a default sender address from module, global, fallback, and request-domain values.
	 *
	 * @param module module prefix used for the {@code DefaultSenderEmail} configuration key
	 * @param fallbackEmail value to use when neither module nor global configuration is defined
	 * @return resolved sender address, which may be {@code null} or empty when no source provides a value
	 */
	public static String getDefaultSenderEmail(String module, String fallbackEmail) {
		String senderEmail = Constants.getStringExecuteMacro(module + "DefaultSenderEmail");
		if (Tools.isEmpty(senderEmail)) senderEmail = Constants.getStringExecuteMacro("defaultSenderEmail");
		if (Tools.isEmpty(senderEmail)) {
			senderEmail = fallbackEmail;
		}
		if (Tools.isEmpty(senderEmail)) {
			RequestBean rb = SetCharacterEncodingFilter.getCurrentRequestBean();
			if (rb != null) {
				senderEmail = "no-reply@"+rb.getDomain().replace("https://", "").replace("http://", "").replace("www.", "");
			}
		}
		return senderEmail;
	}
}
