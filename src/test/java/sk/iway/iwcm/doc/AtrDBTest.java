package sk.iway.iwcm.doc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import sk.iway.iwcm.DBPool;

class AtrDBTest
{
	@Test
	void getAtributesBindsEachGroupNameAsASeparateParameter() throws Exception
	{
		String firstGroup = "Images\\";
		String secondGroup = "Editor's picks";
		Connection connection = mock(Connection.class);
		PreparedStatement statement = mock(PreparedStatement.class);
		when(connection.prepareStatement(anyString())).thenReturn(statement);
		when(statement.executeQuery()).thenReturn(mock(ResultSet.class));

		try (MockedStatic<DBPool> pool = mockStatic(DBPool.class))
		{
			pool.when(DBPool::getConnection).thenReturn(connection);
			AtrDB.getAtributes(42, firstGroup + "," + secondGroup, null);
		}

		ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
		verify(connection).prepareStatement(sql.capture());
		assertTrue(sql.getValue().contains("dad.atr_group IN (?,?)"));
		assertFalse(sql.getValue().contains(firstGroup));
		assertFalse(sql.getValue().contains(secondGroup));
		verify(statement).setInt(1, 42);
		verify(statement).setString(2, firstGroup);
		verify(statement).setString(3, secondGroup);
		verify(statement).executeQuery();
	}
}
