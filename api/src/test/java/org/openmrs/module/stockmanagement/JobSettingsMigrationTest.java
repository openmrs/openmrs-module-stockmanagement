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

import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Runs the changeset that turns the yes and 1 values of the stock rule and batch job settings into
 * true, against the databases the module supports. Skipped when Docker is not available.
 */
public class JobSettingsMigrationTest extends LiquibaseMigrationTest {
	
	@Test
	public void shouldSetYesAndOneToTrueOnMySQL() throws Exception {
		shouldSetYesAndOneToTrue(new MySQLContainer<>(DockerImageName.parse("mysql:8.0")));
	}
	
	@Test
	public void shouldSetYesAndOneToTrueOnMariaDB() throws Exception {
		shouldSetYesAndOneToTrue(
		    new MySQLContainer<>(DockerImageName.parse("mariadb:10.11").asCompatibleSubstituteFor("mysql")));
	}
	
	@Test
	public void shouldSetYesAndOneToTrueOnPostgreSQL() throws Exception {
		shouldSetYesAndOneToTrue(new PostgreSQLContainer<>(DockerImageName.parse("postgres:15")));
	}
	
	private void shouldSetYesAndOneToTrue(JdbcDatabaseContainer<?> container) throws Exception {
		assumeTrue(DockerClientFactory.instance().isDockerAvailable());
		try (JdbcDatabaseContainer<?> database = container) {
			database.start();
			try (Connection connection = database.createConnection("")) {
				execute(connection, "CREATE TABLE global_property (property VARCHAR(255) PRIMARY KEY, property_value TEXT)",
				    "INSERT INTO global_property VALUES ('stockmanagement.enableStockRuleJob', 'YES')",
				    "INSERT INTO global_property VALUES ('stockmanagement.enableStockBatchJob', '1')",
				    // another setting with the same values stays as it is
				    "INSERT INTO global_property VALUES ('stockmanagement.otherSetting', 'yes')");
				
				runChangeSets(connection, "stockmanagement-O3-6352-", 1);
				
				assertEquals("true", queryString(connection,
				    "SELECT property_value FROM global_property WHERE property = 'stockmanagement.enableStockRuleJob'"));
				assertEquals("true", queryString(connection,
				    "SELECT property_value FROM global_property WHERE property = 'stockmanagement.enableStockBatchJob'"));
				assertEquals("yes", queryString(connection,
				    "SELECT property_value FROM global_property WHERE property = 'stockmanagement.otherSetting'"));
			}
		}
	}
}
