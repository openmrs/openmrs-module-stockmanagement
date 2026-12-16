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

import org.openmrs.module.stockmanagement.api.IPagingInfo;
import org.openmrs.module.stockmanagement.api.PagingInfoBase;

import java.util.List;

public class Result<T> extends PagingInfoBase implements IPagingInfo {
	
	private List<T> data;
	
	private Integer page;
	
	private Integer firstResult;
	
	private Integer pageSize;
	
	private Long totalRecordCount;
	
	private boolean loadRecordCount;
	
	public Result() {
	}
	
	public Result(List<T> data, long totalRecordCount) {
		this.data = data;
		this.totalRecordCount = totalRecordCount;
	}
	
	public List<T> getData() {
		return data;
	}
	
	public void setData(List<T> data) {
		this.data = data;
	}
	
	public Integer getPageIndex() {
		if (firstResult != null && pageSize != null && pageSize > 0) {
			return firstResult / pageSize;
		}
		return page;
	}
	
	public void setPageIndex(Integer page) {
		this.page = page;
		this.firstResult = null;
		loadRecordCount = true;
	}
	
	public Integer getFirstResult() {
		if (firstResult != null) {
			return firstResult;
		}
		return page != null && pageSize != null ? page * pageSize : null;
	}
	
	/**
	 * Sets the row offset of the first record to return. Unlike {@link #setPageIndex(Integer)}, the
	 * offset does not have to be a multiple of the page size.
	 */
	public void setFirstResult(Integer firstResult) {
		this.firstResult = firstResult;
		this.page = null;
		loadRecordCount = true;
	}
	
	public Integer getPageSize() {
		return pageSize;
	}
	
	public void setPageSize(Integer pageSize) {
		loadRecordCount = true;
		this.pageSize = pageSize;
	}
	
	public Long getTotalRecordCount() {
		return totalRecordCount;
	}
	
	public void setTotalRecordCount(Long totalRecordCount) {
		this.totalRecordCount = totalRecordCount;
		
		// If the total records is set to anything other than null, than don't reload the count
		this.loadRecordCount = totalRecordCount == null;
	}
	
	public boolean shouldLoadRecordCount() {
		return loadRecordCount;
	}
	
	public void setLoadRecordCount(boolean loadRecordCount) {
		this.loadRecordCount = loadRecordCount;
	}
	
	@Override
	public void copyPagingInfoTo(IPagingInfo pagingInfo) {
		pagingInfo.setPageSize(getPageSize());
		pagingInfo.setFirstResult(getFirstResult());
		pagingInfo.setTotalRecordCount(getTotalRecordCount());
	}
	
}
