package sk.iway.iwcm.components.seo;

public class SeoKeyword
{
	private int seoKeywordId;
	private String name;
	private String domain;
	private String searchBot;
	
	public String getDomain()
	{
		return domain;
	}
	public void setDomain(String domain)
	{
		this.domain = domain;
	}
	
	public int getSeoKeywordId()
	{
		return seoKeywordId;
	}
	public void setSeoKeywordId(int seoKeywordId)
	{
		this.seoKeywordId = seoKeywordId;
	}
	public String getName()
	{
		return name;
	}
	public void setName(String name)
	{
		this.name = name;
	}
	public String getSearchBot()
	{
		return searchBot;
	}
	public void setSearchBot(String searchBot)
	{
		this.searchBot = searchBot;
	}
}
