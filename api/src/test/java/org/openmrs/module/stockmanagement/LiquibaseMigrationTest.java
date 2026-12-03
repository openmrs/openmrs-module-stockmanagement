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

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import liquibase.Contexts;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.DirectoryResourceAccessor;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.io.TempDir;

/**
 * Support for tests that run some of the module's Liquibase changesets against a real database.
 */
public abstract class LiquibaseMigrationTest {
	
	private static final String CHANGE_SET_END = "</changeSet>";
	
	static {
		// The Testcontainers version that comes with openmrs-api defaults to a Docker API version that
		// Docker 29 and later reject, which would silently skip these tests
		if (System.getProperty("api.version") == null) {
			System.setProperty("api.version", "1.41");
		}
	}
	
	@TempDir
	Path changeLogDirectory;
	
	/**
	 * Runs the changesets whose id starts with the given prefix, in changelog order.
	 * 
	 * @param idPrefix the start of the changeset ids, for example stockmanagement-O3-6310-
	 * @param expectedCount how many changesets have that prefix, so that a new one is not left untested
	 */
	protected void runChangeSets(Connection connection, String idPrefix, int expectedCount) throws Exception {
		String changeLog;
		try (InputStream stream = getClass().getClassLoader().getResourceAsStream("liquibase.xml")) {
			changeLog = IOUtils.toString(stream, StandardCharsets.UTF_8);
		}
		int rootStart = changeLog.indexOf("<databaseChangeLog");
		String root = changeLog.substring(rootStart, changeLog.indexOf('>', rootStart) + 1);
		List<String> changeSets = new ArrayList<>();
		int start = changeLog.indexOf("<changeSet ");
		while (start >= 0) {
			int end = changeLog.indexOf(CHANGE_SET_END, start) + CHANGE_SET_END.length();
			if (changeLog.substring(start, changeLog.indexOf('>', start)).contains("id=\"" + idPrefix)) {
				changeSets.add(changeLog.substring(start, end));
			}
			start = changeLog.indexOf("<changeSet ", end);
		}
		assertEquals(expectedCount, changeSets.size());
		Files.write(changeLogDirectory.resolve("changelog.xml"),
		    (root + String.join("\n", changeSets) + "</databaseChangeLog>").getBytes(StandardCharsets.UTF_8));
		
		Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connection));
		try (DirectoryResourceAccessor resources = new DirectoryResourceAccessor(changeLogDirectory)) {
			new Liquibase("changelog.xml", resources, database).update(new Contexts());
		}
		// Liquibase leaves the connection in a transaction, which PostgreSQL aborts on the first failed statement
		connection.setAutoCommit(true);
	}
	
	protected String queryString(Connection connection, String sql) throws SQLException {
		try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
			return result.next() ? result.getString(1) : null;
		}
	}
	
	protected void execute(Connection connection, String... statements) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			for (String sql : statements) {
				statement.execute(sql);
			}
		}
	}
}
