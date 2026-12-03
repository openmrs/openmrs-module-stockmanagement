/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Runs the changesets that drop the operation type tables, the location tree table and the triggers
 * on core's location table, against the databases the module supports. Skipped when Docker is not
 * available.
 */
public class ObsoleteTablesMigrationTest extends LiquibaseMigrationTest {
	
	private static final String[] TRIGGERS = { "stockmgmt_location_after_insert", "stockmgmt_location_before_update",
	        "stockmgmt_location_after_update", "stockmgmt_location_after_delete" };
	
	private static final String[] TRIGGER_EVENTS = { "AFTER INSERT", "BEFORE UPDATE", "AFTER UPDATE", "AFTER DELETE" };
	
	@Test
	public void shouldDropObsoleteTablesAndTriggersOnMySQL() throws Exception {
		try (MySQLContainer<?> mysql = new MySQLContainer<>(DockerImageName.parse("mysql:8.0"))) {
			mysql.withCommand("--log-bin-trust-function-creators=1");
			shouldDropObsoleteTablesAndTriggers(mysql);
		}
	}
	
	@Test
	public void shouldDropObsoleteTablesAndTriggersOnMariaDB() throws Exception {
		shouldDropObsoleteTablesAndTriggers(
		    new MySQLContainer<>(DockerImageName.parse("mariadb:10.11").asCompatibleSubstituteFor("mysql")));
	}
	
	@Test
	public void shouldDropObsoleteTablesAndTriggersOnPostgreSQL() throws Exception {
		shouldDropObsoleteTablesAndTriggers(new PostgreSQLContainer<>(DockerImageName.parse("postgres:15")));
	}
	
	private void shouldDropObsoleteTablesAndTriggers(JdbcDatabaseContainer<?> container) throws Exception {
		assumeTrue(DockerClientFactory.instance().isDockerAvailable());
		try (JdbcDatabaseContainer<?> database = container) {
			database.start();
			try (Connection connection = database.createConnection("")) {
				createSchemaBeforeTheDrop(connection);
				createTriggers(connection, database instanceof PostgreSQLContainer);
				execute(connection, "INSERT INTO location VALUES (1, 'Store')");
				assertEquals("1", queryString(connection, "SELECT COUNT(*) FROM stockmgmt_location_tree"));
				
				runChangeSets(connection, "stockmanagement-O3-6315-", 7);
				
				assertEquals("0", count(connection, "information_schema.tables", "table_name IN ('stockmgmt_location_tree',"
				        + " 'stockmgmt_stock_operation_type', 'stockmgmt_operation_type_location_scope')"));
				assertEquals("0", count(connection, "information_schema.columns", "column_name = 'operation_type_id'"));
				assertEquals("0",
				    count(connection, "information_schema.triggers", "trigger_name LIKE 'stockmgmt_location_%'"));
				if (database instanceof PostgreSQLContainer) {
					assertEquals("0", count(connection, "pg_proc", "proname LIKE 'stockmgmt_location_%'"));
				}
				
				// a trigger left behind would fail here, because the table it writes to is gone
				execute(connection, "INSERT INTO location VALUES (2, 'Pharmacy')",
				    "UPDATE location SET name = 'Main Pharmacy' WHERE location_id = 2",
				    "DELETE FROM location WHERE location_id = 2");
				assertEquals("RECEIPT", queryString(connection,
				    "SELECT operation_type FROM stockmgmt_stock_operation WHERE stock_operation_id = 1"));
				assertEquals("RECEIPT", queryString(connection,
				    "SELECT operation_type FROM stockmgmt_user_role_scope_operation_type WHERE user_role_scope_operation_type_id = 1"));
			}
		}
	}
	
	private String count(Connection connection, String table, String where) throws SQLException {
		return queryString(connection, "SELECT COUNT(*) FROM " + table + " WHERE " + where);
	}
	
	/**
	 * Creates the tables the changesets touch as the earlier 4.0 changesets leave them: the operation
	 * tables have both the old id column and the new name column, and no foreign key to the type table.
	 */
	private void createSchemaBeforeTheDrop(Connection connection) throws SQLException {
		execute(connection, "CREATE TABLE location (location_id INT PRIMARY KEY, name VARCHAR(50))",
		    "CREATE TABLE stockmgmt_location_tree (child_location_id INT)",
		    "CREATE TABLE stockmgmt_stock_operation_type (stock_operation_type_id INT PRIMARY KEY,"
		            + " operation_type VARCHAR(50))",
		    "CREATE TABLE stockmgmt_operation_type_location_scope (stock_operation_type_location_scope_id INT PRIMARY KEY,"
		            + " stock_operation_type_id INT, CONSTRAINT stockmgmt_operation_type_loc_scope_on_operation_type_fk"
		            + " FOREIGN KEY (stock_operation_type_id)"
		            + " REFERENCES stockmgmt_stock_operation_type (stock_operation_type_id))",
		    "CREATE TABLE stockmgmt_stock_operation (stock_operation_id INT PRIMARY KEY, operation_type_id INT,"
		            + " operation_type VARCHAR(50) NOT NULL)",
		    "CREATE TABLE stockmgmt_user_role_scope_operation_type (user_role_scope_operation_type_id INT PRIMARY KEY,"
		            + " operation_type_id INT, operation_type VARCHAR(50) NOT NULL)",
		    // MySQL and MariaDB keep the index of a dropped foreign key, so each column is dropped with an index on it
		    "CREATE INDEX stockmgmt_stock_operation_operation_type_fk ON stockmgmt_stock_operation (operation_type_id)",
		    "CREATE INDEX stockmgmt_user_role_scope_operation_type_on_operation_type_fk"
		            + " ON stockmgmt_user_role_scope_operation_type (operation_type_id)",
		    "INSERT INTO stockmgmt_stock_operation_type VALUES (1, 'receipt')",
		    "INSERT INTO stockmgmt_operation_type_location_scope VALUES (1, 1)",
		    "INSERT INTO stockmgmt_stock_operation VALUES (1, 1, 'RECEIPT')",
		    "INSERT INTO stockmgmt_user_role_scope_operation_type VALUES (1, 1, 'RECEIPT')");
	}
	
	/**
	 * Creates triggers with the names the module gave them. Each one writes to the location tree table,
	 * so none can be left behind once that table is dropped.
	 */
	private void createTriggers(Connection connection, boolean postgreSQL) throws SQLException {
		for (int i = 0; i < TRIGGERS.length; i++) {
			String row = TRIGGER_EVENTS[i].endsWith("DELETE") ? "OLD" : "NEW";
			String insert = "INSERT INTO stockmgmt_location_tree (child_location_id) VALUES (" + row + ".location_id)";
			if (postgreSQL) {
				execute(connection,
				    "CREATE FUNCTION " + TRIGGERS[i] + "() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN " + insert
				            + "; RETURN " + row + "; END $$",
				    "CREATE TRIGGER " + TRIGGERS[i] + " " + TRIGGER_EVENTS[i] + " ON location FOR EACH ROW EXECUTE FUNCTION "
				            + TRIGGERS[i] + "()");
			} else {
				execute(connection,
				    "CREATE TRIGGER " + TRIGGERS[i] + " " + TRIGGER_EVENTS[i] + " ON location FOR EACH ROW " + insert);
			}
		}
	}
}
