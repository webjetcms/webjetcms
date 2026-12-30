package sk.iway.iwcm.components.seo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeVisitor;

import sk.iway.iwcm.common.SearchTools;

@SuppressWarnings("java:S1659")
public class SeoTools
{
	private static List<String> middleSentences, maxSentences, middleWords, maxWords;
	private static int sentencesCount, wordsCount, complexWordsCount;

	protected SeoTools() {
		//utility class
	}

	private static final Pattern HIDDEN_STYLE = Pattern.compile(
		"(?i)(?:^|;)\\s*(?:display\\s*:\\s*none|visibility\\s*:\\s*hidden)\\s*(?:!\\s*important\\s*)?(?:;|$)");

	public static Element visibleBody(String html) {
		Element body = Jsoup.parseBodyFragment(SearchTools.removeCommands(html)).body();
		body.select("script,style,noscript,template,[hidden],[aria-hidden=true]").remove();
		for (Element element : body.select("[style]")) {
			if (HIDDEN_STYLE.matcher(element.attr("style")).find()) element.remove();
		}
		return body;
	}

	/** Preserve inline text and separate blocks so a phrase cannot span two paragraphs. */
	public static String keywordText(Element body) {
		StringBuilder text = new StringBuilder();
		body.traverse(new NodeVisitor() {
			@Override
			public void head(Node node, int depth) {
				if (node instanceof TextNode part) text.append(part.text());
				else if (node instanceof Element tag && tag.isBlock()) text.append('\n');
				else if (node.nameIs("br")) text.append(' ');
			}

			@Override
			public void tail(Node node, int depth) {
				if (node instanceof Element tag && tag.isBlock()) text.append('\n');
			}
		});
		return text.toString().replaceAll("\\h+", " ");
	}

	/**
	 * Metoda vracia zoznam objektov typu Density, ktory je vhodny na zobrazenie v tabulke.
	 *
	 * @param html			zdrojovy kod stranky
	 * @param keywords	klucove slova oddelene bodkociarkou ;
	 * @return
	 */
	public static List<Density> getKeywordDensityTable(String html, String [] keywords){
		List<Density> keywordDensityList = new ArrayList<>();
		if (keywords == null || keywords.length == 0) return keywordDensityList;

		Element body = visibleBody(html);

		List<String> h1Elements = body.select("h1").eachText();
		List<String> h2Elements = body.select("h2").eachText();
		List<String> h3Elements = body.select("h3").eachText();
		List<String> strongElements = body.select("strong,b").eachText();
		List<String> italicElements = body.select("i,em").eachText();
		List<String> linkElements = body.select("a").eachText();

		String source = keywordText(body).toLowerCase(Locale.ROOT);
		for(String keyword : keywords){
			if (StringUtils.isBlank(keyword)) continue;
			keyword = keyword.strip().toLowerCase(Locale.ROOT);
			Density keywordDensity = new Density(keyword);
			keywordDensity.incrementH1(countOccurrences(h1Elements, keyword));
			keywordDensity.incrementH2(countOccurrences(h2Elements, keyword));
			keywordDensity.incrementH3(countOccurrences(h3Elements, keyword));
			keywordDensity.incrementStrong(countOccurrences(strongElements, keyword));
			keywordDensity.incrementItalics(countOccurrences(italicElements, keyword));
			keywordDensity.incrementLink(countOccurrences(linkElements, keyword));
			keywordDensity.incrementAlltogether(StringUtils.countMatches(source, keyword));
			keywordDensityList.add(keywordDensity);
		}

		return keywordDensityList;
	}

	private static int countOccurrences(List<String> texts, String keyword) {
		return texts.stream().mapToInt(text -> StringUtils.countMatches(text.toLowerCase(Locale.ROOT), keyword)).sum();
	}

	public static void countSentences(String html, int middle, int max){
		middleSentences = new ArrayList<>();
		maxSentences = new ArrayList<>();
		html = html.replaceAll("\\<[^>]*>","");
		html = html.replaceAll("\\![^!]*!","");
		if(html != null && html.contains(".")){
			String[] sentences = html.split("[.!?]");
			sentencesCount = sentences.length;
			for(int i=0; i < sentencesCount; i++){
				String[] words = sentences[i].split(" ");
				if(words.length >= middle && words.length < max){
					middleSentences.add(sentences[i]+".");
				}
				if(words.length >= max){
					maxSentences.add(sentences[i]+".");
				}
			}
		}
	}

	public static void countWords(String html, int middle, int max){
		middleWords = new ArrayList<>();
		maxWords = new ArrayList<>();
		complexWordsCount = 0;
		html = html.replaceAll("\\<[^>]*>","");
		html = html.replaceAll("\\![^!]*!","");
		html = html.replaceAll("[.!?]", " ");
		if(html != null && html.contains(" ")){
			String[] words = html.split(" ");
			wordsCount = words.length;
			for(int i=0; i< wordsCount; i++){	//prejde cez kazde slovo
				if(getSyllableCount(words[i]) > 2)
					complexWordsCount++;
				if(words[i].length() >= middle && words[i].length() < max){
					middleWords.add(words[i]);
				}
				if(words[i].length() >= max){
					maxWords.add(words[i]);
				}
			}
		}
	}

	/**
	 * Analyzuje čitateľnosť textu
	 * Používa techniku analyzy Gunning fog index - pre angličtinu -> možná nepresnosť
	 * a mnou navrhnutu funkciu pre počítanie slabík -> =dalšia možná nepresnosť
	 * Odhaduje počet rokov vzdelávania potrebný na porozumenie textu.
	 * Z praxe: 6 znamená vynikajúcu čitateľnosť. 8 až 10 sú časopisové a novinové články, poviedky, ľahko čitateľné a pochopiteľné.
	 * Index 11 až 14 už dosahujú odbornejšie články. Vedecké práce sa zvyčajne dostávajú na úroveň 15 až 20 a vyžadujú už od čitateľa plnú sústredenosť.
	 * Index nad 20 majú len texty, pri ktorých pisateľ celkom ignoruje čitateľa.
	 */
	public static double textReadibility(){
		return (0.4*(wordsCount/(double)sentencesCount)+100*(complexWordsCount/(double)wordsCount));
	}

	public static List<String> getMiddleSentences(){
		return middleSentences;
	}

	public static List<String> getMaxSentences(){
		return maxSentences;
	}

	public static List<String> getMiddleWords(){
		return middleWords;
	}

	public static List<String> getMaxWords(){
		return maxWords;
	}

	private static int getSyllableCount(String word)
	{
		int syllableCount = 0;
		Scanner sc = new Scanner(word);
		sc.useDelimiter("[aeiouyáéíúóýô]+");

		while(sc.hasNext())
		{
			syllableCount++;
			sc.next();
		}

		sc.close();

		if(word.startsWith("a") || word.startsWith("e") || word.startsWith("i") || word.startsWith("o") || word.startsWith("u") || word.startsWith("á")
					|| word.startsWith("é") || word.startsWith("í") || word.startsWith("ó") || word.startsWith("ú"))
		{
			syllableCount++;
		}

		return syllableCount;
	}
}
