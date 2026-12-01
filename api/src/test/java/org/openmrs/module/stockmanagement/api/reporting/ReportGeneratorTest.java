/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.reporting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

public class ReportGeneratorTest {
	
	private static String inUtc(Date date) {
		SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS");
		format.setTimeZone(TimeZone.getTimeZone("UTC"));
		return format.format(date);
	}
	
	private static String inServerTimeZone(Date date) {
		return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS").format(date);
	}
	
	@ParameterizedTest
	@CsvSource({ "2026-11-05T10:20:30.123+0300, 2026-11-05T07:20:30.123",
	        "2026-11-05T10:20:30.123+03:00, 2026-11-05T07:20:30.123", "2026-11-05T10:20:30.123Z, 2026-11-05T10:20:30.123",
	        "2026-11-05T10:20:30+0300, 2026-11-05T07:20:30.000", "2026-11-05T10:20:30+03:00, 2026-11-05T07:20:30.000",
	        "2026-11-05T10:20:30Z, 2026-11-05T10:20:30.000" })
	public void parseDate_shouldReadAValueWithAnOffsetAsThatInstant(String value, String expectedInUtc) throws Exception {
		assertEquals(expectedInUtc, inUtc(ReportGenerator.parseDate(value)));
	}
	
	@ParameterizedTest
	@CsvSource({ "2026-11-05T10:20:30.123, 2026-11-05T10:20:30.123", "2026-11-05T10:20:30, 2026-11-05T10:20:30.000",
	        "2026-11-05 10:20:30, 2026-11-05T10:20:30.000", "2026-11-05, 2026-11-05T00:00:00.000" })
	public void parseDate_shouldReadAValueWithoutAnOffsetInTheServerTimeZone(String value, String expected)
	        throws Exception {
		assertEquals(expected, inServerTimeZone(ReportGenerator.parseDate(value)));
	}
	
	@ParameterizedTest
	@ValueSource(strings = { "2026-02-30", "2026-11-05T25:00:00", "2026-11-05T10:20", "05-11-2026", "2026-11-05 extra", "" })
	public void parseDate_shouldRejectAValueThatIsNotAValidDate(String value) {
		assertThrows(ParseException.class, () -> ReportGenerator.parseDate(value));
	}
}
