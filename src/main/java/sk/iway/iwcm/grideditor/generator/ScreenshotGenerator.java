package sk.iway.iwcm.grideditor.generator;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URISyntaxException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.ImageTools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;


public class ScreenshotGenerator {

    private ScreenshotGenerator() {

    }

    /**
     * Vyvtori nahlad stranky
     * Pozor, potrebne pripojit Phantomjs binarny subor
     * @param properties - parametre pre metodu
     */
    public static ScreenShotPropBean generatePreview(ScreenShotPropBean properties)
    {
        IwcmFile f1 = new IwcmFile(Constants.getString("grideditorPhantomjsPath")+getRuntimeFile());
        IwcmFile f2 = new IwcmFile("C:/"+ScreenshotGenerator.getRuntimeFile());
        if(!f1.exists() && f2.exists())
        {
            f1 = f2;
        }
        String error = "";
        if (!f1.isFile())
        {
            error = "Binarny subor Phantomjs neexistuje nie je mozne generovat nahlady. Subor: " + f1.getAbsolutePath();
            Logger.debug(ScreenshotGenerator.class, error);
            properties.getErrors().add(error);
        }
        else
        {
            //JS skript na generovanie nahladu
            String script = Constants.getServletContext().getRealPath("/components/grideditor/phantom/phantomjs_screenshot.js");
            if (script == null || !new File(script).isFile())
            {
                error = "JS subor pre Phantomjs neexistuje nie je mozne generovat nahlady. Subor: " + script;
                Logger.debug(ScreenshotGenerator.class, error);
                properties.getErrors().add(error);
                properties.setResultNumber(5);
                return properties;
            }
            try
            {
                FileTools.validateCommandPath(script);
                String url = properties.getScreenshotUrl();
                if (Tools.isEmpty(url))
                {
                    throw new IllegalArgumentException("Missing screenshot URL");
                }
                if (!url.contains("://"))
                {
                    url = "http://" + url;
                }
                URI uri = new URI(url);
                if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                        || uri.getHost() == null || uri.getUserInfo() != null || uri.getRawAuthority().endsWith(":"))
                {
                    throw new IllegalArgumentException("Invalid screenshot URL");
                }

                String generatedScreenshotFileName = convertDomainToImageName(uri.getHost() + uri.getPath());
                String defaultScreenshotFilePath = Constants.getString("phantomjsFileUrl")+"screenshots/"+generatedScreenshotFileName;
                String outputPath = new File(fixImagePath(properties.getSaveImageToPath(), defaultScreenshotFilePath)).getAbsolutePath();
                FileTools.validateCommandPath(outputPath);
                if (!ImageTools.isImage(outputPath))
                {
                    throw new IllegalArgumentException("Invalid screenshot image extension");
                }
                IwcmFile parent = new IwcmFile(outputPath).getParentFile();
                if (!parent.exists())
                {
                    parent.mkdirs();
                }

                String[] args = {
                    f1.getAbsolutePath(), script, url, outputPath,
                    Integer.toString(properties.getImageWidth()), Integer.toString(properties.getImageHeight()),
                    Integer.toString(properties.getZoom()), Integer.toString(properties.getTimeDelayMilisecond()),
                    Tools.getStringValue(properties.getCookieHtmlData(), ""), getDomainName(url),
                    Boolean.toString(properties.isAutoHeigth())
                };
                Process proc = new ProcessBuilder(args).start();
                if(properties.isDebug())
                {
                    InputStream stderr = proc.getErrorStream();
                    BufferedReader br = new BufferedReader(new InputStreamReader(stderr, Constants.FILE_ENCODING));
                    String line = null;
                    while ((line = br.readLine()) != null)
                    {
                        Logger.debug(ScreenshotGenerator.class, "Status for "+properties.getScreenshotUrl()+" : "+line);
                        if(Tools.isNotEmpty(line))
                        {
                            properties.getPhantomErrors().add(line);
                        }
                    }
                    br.close();
                }
                properties.setResultNumber(proc.waitFor());
                Logger.debug(ScreenshotGenerator.class,"exitValue: "+ properties.getResultNumber()+" "+outputPath);
                properties.setSaveImageToPath(outputPath);
            }
            catch (Exception ex)
            {
                properties.setResultNumber(5);
                properties.getErrors().add(Prop.getInstance().getText("html_area.insert_image.error_occured"));
                sk.iway.iwcm.Logger.error(ex);
            }
            return properties;
        }
        properties.setResultNumber(4);
        return properties;
    }

    /** Ak je cesta relafivna, doplni absolutnu. Ak cesta konci na lomitko, doplni "image.jpg". Ak cesta neobsahuje bodku (priponu), doplni ".jpg"
     *
     * @param imagePath
     * @param defaultPath
     * @return
     */
    private static String fixImagePath(String imagePath,String defaultPath)
    {
        String fixedPath = imagePath;
        if(Tools.isNotEmpty(imagePath))
        {
            if(fixedPath.endsWith("/"))
            {
                fixedPath =  fixedPath+"image.jpg" ;
            }
            else if (new File(fixedPath).getName().indexOf('.') == -1)
            {
                fixedPath = fixedPath + ".jpg";
            }

            if(fixedPath.startsWith("/"))
            {
                fixedPath = Tools.getRealPath(fixedPath);
            }
            return fixedPath;
        }
        return defaultPath;
    }

    public static String convertDomainToImageName (String str)
    {
        return (((str.replace("http://", "")).replace("www.","")).replace("/","")).replace(".","_")+".jpg";
    }

    /**
     *
     * @return vrati meno RuntimeFile-u "phantomjs" a pre Win "phantomjs.exe"
     */
    public static String getRuntimeFile()
    {
        String result = "phantomjs";
        if (System.getProperty("os.name").indexOf("Windows") != -1)
        {
            result  = "phantomjs.exe";
        }
        return result ;
    }

    public static String getDomainName(String url){
        try
        {
            URI uri = new URI(url);
            String domain = uri.getHost();
            if(domain != null)
            {
                return domain.startsWith("www.") ? domain.substring(4) : domain;
            }
        }
        catch (URISyntaxException use)
        {
            sk.iway.iwcm.Logger.error(use);
        }
        return "";
    }
}
