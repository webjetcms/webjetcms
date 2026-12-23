package sk.iway.iwcm.components.news;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.components.news.criteria.DatabaseCriteria;

class NewsQueryInConditionTest
{
	private int originalDatabaseType;
	private int originalMaxItems;

	@BeforeEach
	void setUp()
	{
		originalDatabaseType = Constants.DB_TYPE;
		originalMaxItems = Constants.getInt("dbInClauseMaxItems");
		Constants.DB_TYPE = Constants.DB_ORACLE;
		Constants.setInt("dbInClauseMaxItems", 1000);
	}

	@AfterEach
	void tearDown()
	{
		Constants.DB_TYPE = originalDatabaseType;
		Constants.setInt("dbInClauseMaxItems", originalMaxItems);
	}

	@Test
	void integerFiltersAndRepeatedSearchValuesProduceSeparateInLists()
	{
		NewsActionBean bean = new NewsActionBean();
		NewsQuery news = new NewsQuery();
		bean.setNewsQuery(news);
		bean.getFilter().put("DOCID_in", List.of(" 14, 16 | 18 "));
		bean.getSearch().put("sortpriority_IN", List.of("-2147483648, 0", "-1|2147483647"));
		ReflectionTestUtils.invokeMethod(bean, "addFilter");
		ReflectionTestUtils.invokeMethod(bean, "addSearch");

		String sql = ReflectionTestUtils.invokeMethod(news, "getSelectSql", true, true);
		assertTrue(sql.contains("(d.doc_id IN (14,16,18)) AND (d.sort_priority IN (-2147483648,0,-1,2147483647))"));
		assertEquals(List.of(), ReflectionTestUtils.getField(news, "arguments"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"", " ", ",16", "16|", "16,,18", "16| |18", "16,abc", "1.5", "2147483648", "-2147483649"})
	void invalidIntegerListMatchesNothingAndBindsNoPartialValues(String value)
	{
		NewsActionBean bean = new NewsActionBean();
		NewsQuery news = new NewsQuery();
		bean.setNewsQuery(news);
		bean.getFilter().put("DOCID_in", List.of("14", value));
		ReflectionTestUtils.invokeMethod(bean, "addFilter");

		String sql = ReflectionTestUtils.invokeMethod(news, "getSelectSql", true, true);
		assertTrue(sql.contains("WHERE (1=0)"));
		assertEquals(List.of(), ReflectionTestUtils.getField(news, "arguments"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"TITLE", "DATECREATED", "AVAILABLE"})
	void inIsIgnoredForNonIntegerFields(String field)
	{
		assertNull(ReflectionTestUtils.invokeMethod(new NewsActionBean(), "parseCriteria", field, "in", List.of("1,2")));
	}

	@ParameterizedTest
	@ValueSource(ints = {Constants.DB_MYSQL, Constants.DB_PGSQL, Constants.DB_ORACLE, Constants.DB_MSSQL})
	void dataAndCountQueriesSplitIntegerListsAndKeepOtherFiltersBound(int databaseType)
	{
		Constants.DB_TYPE = databaseType;
		List<Integer> ids = IntStream.rangeClosed(1, 2001).boxed().toList();
		String first = StringUtils.join(ids.subList(0, 1000), ",");
		String second = StringUtils.join(ids.subList(1000, 2000), ",");
		String included = "(d.group_id IN (" + first + ") OR d.group_id IN (" + second + ") OR d.group_id IN (2001))";
		String excluded = "(d.doc_id NOT IN (" + first + ") AND d.doc_id NOT IN (" + second + ") AND d.doc_id NOT IN (2001))";

		for (boolean count : List.of(false, true))
		{
			NewsQuery news = new NewsQuery();
			news.addCriteria(DatabaseCriteria.equal(FieldEnum.TITLE, "Before"));
			news.addCriteria(DatabaseCriteria.in(FieldEnum.GROUP_ID, ids));
			news.addCriteria(DatabaseCriteria.notIn(FieldEnum.DOC_ID, ids));
			news.addCriteria(DatabaseCriteria.equal(FieldEnum.AVAILABLE, true));

			String sql = ReflectionTestUtils.invokeMethod(news, "getSelectSql", count, true);
			assertTrue(sql.contains("d.title = ? AND " + included + " AND " + excluded + " AND d.available = ?"));
			assertEquals(List.of("Before", true), ReflectionTestUtils.getField(news, "arguments"));
		}
	}

	@Test
	void bindsListsWithTextMixedTypesOrNullAndListsForNonIntegerFields()
	{
		NewsQuery news = new NewsQuery();
		news.addCriteria(DatabaseCriteria.in(FieldEnum.TITLE, "R&D", "O'Brien"));
		news.addCriteria(DatabaseCriteria.notIn(FieldEnum.DOC_ID, 14, null));
		news.addCriteria(DatabaseCriteria.in(FieldEnum.GROUP_ID, 16, "18"));
		news.addCriteria(DatabaseCriteria.in(FieldEnum.PEREX_GROUP, 21));

		String sql = ReflectionTestUtils.invokeMethod(news, "getSelectSql", true, true);
		assertTrue(sql.contains("(d.title IN (?,?)) AND (d.doc_id NOT IN (?,?)) AND (d.group_id IN (?,?)) AND (d.perex_group IN (?))"));
		assertEquals(Arrays.asList("R&D", "O'Brien", 14, null, 16, "18", 21), ReflectionTestUtils.getField(news, "arguments"));
	}
}
