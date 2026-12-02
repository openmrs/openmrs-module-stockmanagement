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
import static org.junit.jupiter.api.Assertions.assertThrows;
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
 * Runs the changesets that merge the duplicate parties of a location and then allow one party per
 * location, against the databases the module supports. Skipped when Docker is not available.
 */
public class PartyMigrationTest extends LiquibaseMigrationTest {
	
	@Test
	public void shouldMergeDuplicatePartiesOnMySQL() throws Exception {
		shouldMergeDuplicateParties(new MySQLContainer<>(DockerImageName.parse("mysql:8.0")));
	}
	
	@Test
	public void shouldMergeDuplicatePartiesOnMariaDB() throws Exception {
		shouldMergeDuplicateParties(
		    new MySQLContainer<>(DockerImageName.parse("mariadb:10.11").asCompatibleSubstituteFor("mysql")));
	}
	
	@Test
	public void shouldMergeDuplicatePartiesOnPostgreSQL() throws Exception {
		shouldMergeDuplicateParties(new PostgreSQLContainer<>(DockerImageName.parse("postgres:15")));
	}
	
	private void shouldMergeDuplicateParties(JdbcDatabaseContainer<?> container) throws Exception {
		assumeTrue(DockerClientFactory.instance().isDockerAvailable());
		try (JdbcDatabaseContainer<?> database = container) {
			database.start();
			try (Connection connection = database.createConnection("")) {
				execute(connection,
				    "CREATE TABLE stockmgmt_party (party_id INT PRIMARY KEY, location_id INT, stock_source_id INT)",
				    "CREATE TABLE stockmgmt_stock_operation (stock_operation_id INT PRIMARY KEY, source_id INT, destination_id INT)",
				    "CREATE TABLE stockmgmt_stock_item_transaction (stock_item_transaction_id INT PRIMARY KEY, party_id INT)",
				    "CREATE TABLE stockmgmt_reservation_transaction (reservation_transaction_id INT PRIMARY KEY, party_id INT)",
				    // location 1 has three parties and location 2 has one
				    "INSERT INTO stockmgmt_party VALUES (10, 1, NULL)", "INSERT INTO stockmgmt_party VALUES (11, 1, NULL)",
				    "INSERT INTO stockmgmt_party VALUES (12, 1, NULL)", "INSERT INTO stockmgmt_party VALUES (20, 2, NULL)",
				    // the parties of two stock sources, which have no location
				    "INSERT INTO stockmgmt_party VALUES (30, NULL, 5)", "INSERT INTO stockmgmt_party VALUES (31, NULL, 6)",
				    "INSERT INTO stockmgmt_stock_operation VALUES (1, 12, 20)",
				    "INSERT INTO stockmgmt_stock_operation VALUES (2, 30, 11)",
				    "INSERT INTO stockmgmt_stock_item_transaction VALUES (1, 12)",
				    "INSERT INTO stockmgmt_stock_item_transaction VALUES (2, 20)",
				    "INSERT INTO stockmgmt_reservation_transaction VALUES (1, 11)");
				
				runChangeSets(connection, "stockmanagement-O3-6312-", 2);
				
				assertEquals("4", queryString(connection, "SELECT COUNT(*) FROM stockmgmt_party"));
				assertEquals("10", queryString(connection, "SELECT party_id FROM stockmgmt_party WHERE location_id = 1"));
				assertEquals("10>20", queryString(connection,
				    "SELECT CONCAT(source_id, '>', destination_id) FROM stockmgmt_stock_operation WHERE stock_operation_id = 1"));
				assertEquals("30>10", queryString(connection,
				    "SELECT CONCAT(source_id, '>', destination_id) FROM stockmgmt_stock_operation WHERE stock_operation_id = 2"));
				assertEquals("10", queryString(connection,
				    "SELECT party_id FROM stockmgmt_stock_item_transaction WHERE stock_item_transaction_id = 1"));
				assertEquals("20", queryString(connection,
				    "SELECT party_id FROM stockmgmt_stock_item_transaction WHERE stock_item_transaction_id = 2"));
				assertEquals("10", queryString(connection,
				    "SELECT party_id FROM stockmgmt_reservation_transaction WHERE reservation_transaction_id = 1"));
				
				assertThrows(SQLException.class,
				    () -> execute(connection, "INSERT INTO stockmgmt_party VALUES (13, 1, NULL)"));
				// stock source parties have no location, and the index must not limit them to one
				execute(connection, "INSERT INTO stockmgmt_party VALUES (32, NULL, 7)");
			}
		}
	}
}
