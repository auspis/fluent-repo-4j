package ch.lazymaple.f4j.repo.testsupport.util;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import ch.lazymaple.f4j.sql.testsupport.DataUtil.UserRecord;
import ch.lazymaple.f4j.sql.testsupport.TestDatabaseUtil;

public final class DataSourceTestUtil {

    private DataSourceTestUtil() {}

    public static void createUsersTable(DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            TestDatabaseUtil.H2.dropUsersTable(connection);
            TestDatabaseUtil.H2.createUsersTable(connection);
        }
    }

    public static void insertUser(DataSource dataSource, long id, String name, String email) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            TestDatabaseUtil.H2.insertUser(
                    connection, new UserRecord(id, name, email, 30, true, "1995-01-01", "2023-01-01", "{}", "{}"));
        }
    }
}
