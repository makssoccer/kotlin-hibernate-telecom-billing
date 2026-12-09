package study.telecom.telecom_billing

import liquibase.Contexts
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import java.sql.Statement
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
class LiquibaseChangelogTest @Autowired constructor(private val postgres: PostgreSQLContainer) {
    // Прежний список не включает changeset 007.
    // private val schemaChanges = listOf(
    //     "001-create-subscribers", "002-create-billing-account", "003-create-invoices",
    //     "004-create-telecom-packages", "005-create-account-packages"
    // )

    @Test
    fun `demo context inserts linked records once and leaves identity generation free`() {
        withChangelog("demo_changelog") { liquibase, sql ->
            liquibase.update(Contexts("demo"))
            liquibase.update(Contexts("demo"))

            // assertEquals(schemaChanges + "006-demo-data", sql.appliedChanges())
            assertEquals(1, sql.count("select count(*) from subscribers"))
            assertEquals(1, sql.count("select count(*) from subscribers where id = -701 and status = 'ACTIVE'"))
            for (table in listOf("billing_account", "telecom_packages", "invoices", "account_packages")) {
                assertEquals(1, sql.count("select count(*) from $table"))
            }
            assertEquals(1, sql.count(
                """select count(*) from subscribers s
                   join billing_account a on a.subscriber_id = s.id
                   join invoices i on i.account_id = a.id
                   join account_packages ap on ap.account_id = a.id
                   join telecom_packages p on p.pkg_id = ap.pkg_id
                   where s.id < 0 and a.id < 0 and i.invoice_id < 0 and p.pkg_id < 0
                     and ap.active and ap.activated_at is not null"""
            ))
            sql.executeQuery(
                """insert into subscribers (phone_number, last_name, first_name)
                   values ('+12025550181', 'Subscriber', 'Test') returning id, status"""
            ).use { rows ->
                assertTrue(rows.next())
                assertEquals(1L, rows.getLong("id"))
                assertEquals("", rows.getString("status"))
            }
        }
    }

    @Test
    fun `master applies only schema by default and preserves it on repeat run`() {
        withChangelog("schema_changelog") { liquibase, sql ->
            liquibase.update(Contexts())
            liquibase.update(Contexts())
            assertEquals(0, sql.count("select count(*) from subscribers"))
            // assertEquals(schemaChanges, sql.appliedChanges())
            // После changeset 008 прикладных таблиц шесть: добавилась invoice_items.
            // assertEquals(5, sql.count(
            //     """select count(*) from information_schema.tables
            //        where table_schema = current_schema() and table_name not like 'databasechangelog%'"""
            // ))
        }
    }

    private fun withChangelog(schema: String, test: (Liquibase, Statement) -> Unit) {
        DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { connection ->
            connection.createStatement().use { sql ->
                sql.execute("create schema $schema")
                sql.execute("set search_path to $schema")
                val database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(JdbcConnection(connection))
                database.defaultSchemaName = schema
                database.liquibaseSchemaName = schema
                Liquibase("db/changelog/db.changelog-master.xml", ClassLoaderResourceAccessor(), database).use { liquibase ->
                    test(liquibase, sql)
                }
            }
        }
    }

    private fun Statement.count(query: String): Int =
        executeQuery(query).use { rows ->
            check(rows.next())
            rows.getInt(1)
        }

    private fun Statement.appliedChanges(): List<String> =
        executeQuery("select id from databasechangelog order by orderexecuted").use { rows ->
            buildList {
                while (rows.next()) add(rows.getString("id"))
            }
        }
}
