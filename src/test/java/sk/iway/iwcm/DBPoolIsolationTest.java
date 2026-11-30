package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

/** Verifies the shared pool's checkout and isolation contract with either working-version setting. */
class DBPoolIsolationTest
{
    private MockedStatic<Constants> constants;
    private MockedStatic<Logger> logger;
    private int originalDbType;
    private DBPool originalPool;
    private DBPool pool;
    private DataSource dataSource;
    private Connection connection;

    @BeforeEach
    void prepare() throws Exception
    {
        originalDbType = Constants.DB_TYPE;
        originalPool = (DBPool) ReflectionTestUtils.getField(DBPool.class, "instance");
        constants = Mockito.mockStatic(Constants.class);
        logger = Mockito.mockStatic(Logger.class);
        Constants.DB_TYPE = Constants.DB_MYSQL;
        pool = mock(DBPool.class);
        dataSource = mock(DataSource.class);
        connection = mock(Connection.class);
        when(pool.getDataSource("iwcm")).thenReturn(dataSource);
        when(dataSource.getConnection()).thenReturn(connection);
        ReflectionTestUtils.setField(DBPool.class, "instance", pool);
    }

    @AfterEach
    void restore()
    {
        ReflectionTestUtils.setField(DBPool.class, "instance", originalPool);
        Constants.DB_TYPE = originalDbType;
        if (logger != null) logger.close();
        if (constants != null) constants.close();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void defaultDatasourceHonorsRequestedIsolation(boolean branches) throws SQLException
    {
        configureBranches(branches);
        assertSame(connection, DBPool.getConnection());
        verify(connection).setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        assertSame(connection, DBPool.getConnectionReadUncommited());
        verify(connection).setTransactionIsolation(Connection.TRANSACTION_READ_UNCOMMITTED);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void namedDatasourcePreservesLegacyCheckout(boolean branches) throws SQLException
    {
        configureBranches(branches);
        when(pool.getDataSource("reporting")).thenReturn(dataSource);
        assertSame(connection, DBPool.getConnection("reporting"));
        // Both named overloads historically request READ_COMMITTED.
        assertSame(connection, DBPool.getConnectionReadUncommited("reporting"));
        verify(connection, Mockito.times(2)).setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        verify(connection, never()).setTransactionIsolation(Connection.TRANSACTION_READ_UNCOMMITTED);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void oracleSkipsBothIsolationHelpers(boolean branches)
    {
        configureBranches(branches);
        Constants.DB_TYPE = Constants.DB_ORACLE;
        DBPool.setTransactionIsolationReadCommited(connection);
        DBPool.setTransactionIsolationReadUNCommited(connection);
        verifyNoInteractions(connection);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void isolationErrorsAreLoggedAndTheConnectionRemainsUsable(boolean branches) throws SQLException
    {
        configureBranches(branches);
        SQLException inspect = new SQLException("cannot inspect isolation");
        SQLException change = new SQLException("cannot change isolation");
        when(connection.getTransactionIsolation()).thenThrow(inspect).thenReturn(Connection.TRANSACTION_READ_COMMITTED);
        doThrow(change).when(connection).setTransactionIsolation(Connection.TRANSACTION_READ_UNCOMMITTED);
        assertSame(connection, DBPool.getConnection());
        assertSame(connection, DBPool.getConnectionReadUncommited());
        logger.verify(() -> Logger.error(inspect));
        logger.verify(() -> Logger.error(change));
        verify(connection, never()).abort(any());
        verify(connection, never()).close();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void initializationFailureClosesConnection(boolean branches) throws SQLException
    {
        configureBranches(branches);
        doThrow(new SQLException("cannot initialize autoCommit")).when(connection).setAutoCommit(true);
        assertNull(DBPool.getConnection());
        verify(connection).close();
    }

    private void configureBranches(boolean enabled)
    {
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
        constants.when(() -> Constants.getBoolean("branchesEnabled")).thenReturn(enabled);
    }
}
