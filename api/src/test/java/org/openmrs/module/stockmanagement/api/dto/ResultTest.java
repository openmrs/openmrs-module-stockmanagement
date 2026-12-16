/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class ResultTest {
	
	@Test
	public void hasMoreResults_shouldUseTheRowOffset() {
		Result<Object> result = new Result<>();
		result.setFirstResult(1);
		result.setPageSize(2);
		result.setTotalRecordCount(3L);
		assertFalse(result.hasMoreResults());
		
		result.setTotalRecordCount(4L);
		assertTrue(result.hasMoreResults());
	}
	
	@Test
	public void hasMoreResults_shouldNotOverflowForLargeOffsets() {
		Result<Object> result = new Result<>();
		result.setFirstResult(Integer.MAX_VALUE);
		result.setPageSize(10);
		result.setTotalRecordCount(5L);
		assertFalse(result.hasMoreResults());
	}
	
	@Test
	public void setPageIndex_shouldStillPageByPageNumber() {
		Result<Object> result = new Result<>();
		result.setPageIndex(2);
		result.setPageSize(10);
		assertEquals(Integer.valueOf(20), result.getFirstResult());
		assertEquals(Integer.valueOf(2), result.getPageIndex());
	}
	
	@Test
	public void getFirstResult_shouldBeNullWhenNoOffsetIsSet() {
		Result<Object> result = new Result<>();
		result.setFirstResult(null);
		result.setPageSize(10);
		assertNull(result.getFirstResult());
		assertFalse(result.hasMoreResults());
	}
	
	@Test
	public void copyPagingInfoTo_shouldKeepAnOffsetThatIsNotAMultipleOfThePageSize() {
		Result<Object> source = new Result<>();
		source.setFirstResult(1);
		source.setPageSize(2);
		source.setTotalRecordCount(3L);
		
		Result<Object> target = new Result<>();
		source.copyPagingInfoTo(target);
		
		assertEquals(Integer.valueOf(1), target.getFirstResult());
		assertFalse(target.hasMoreResults());
	}
}
