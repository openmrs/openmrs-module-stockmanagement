/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.web.resource;

import org.apache.commons.lang.StringUtils;
import org.openmrs.Location;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.dto.BatchJobSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.Result;
import org.openmrs.module.stockmanagement.api.model.BatchJobStatus;
import org.openmrs.module.stockmanagement.api.model.BatchJobType;
import org.openmrs.module.stockmanagement.api.validator.BatchJobValidator;
import org.openmrs.module.webservices.rest.web.ConversionUtil;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.openmrs.module.webservices.rest.web.annotation.PropertySetter;
import org.openmrs.module.webservices.rest.web.annotation.Resource;
import org.openmrs.module.webservices.rest.web.representation.DefaultRepresentation;
import org.openmrs.module.webservices.rest.web.representation.FullRepresentation;
import org.openmrs.module.webservices.rest.web.representation.RefRepresentation;
import org.openmrs.module.webservices.rest.web.representation.Representation;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.DelegatingResourceDescription;
import org.openmrs.module.webservices.rest.web.response.IllegalRequestException;
import org.openmrs.module.webservices.rest.web.response.ResourceDoesNotSupportOperationException;
import org.openmrs.module.webservices.rest.web.response.ResponseException;
import org.openmrs.module.stockmanagement.api.model.BatchJob;
import org.openmrs.module.stockmanagement.api.model.BatchJobOwner;
import org.openmrs.module.webservices.rest.web.annotation.PropertyGetter;
import org.openmrs.module.webservices.rest.web.resource.impl.AlreadyPaged;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

@Resource(name = RestConstants.VERSION_1 + "/" + ModuleConstants.MODULE_ID
        + "/batchjob", supportedClass = BatchJob.class, supportedOpenmrsVersions = { "1.9.*", "1.10.*", "1.11.*", "1.12.*",
                "2.*" })
public class BatchJobResource extends ResourceBase<BatchJob> {
	
	@Override
	public BatchJob getByUniqueId(String uniqueId) {
		if (StringUtils.isBlank(uniqueId))
			return null;
		
		BatchJobSearchFilter batchJobSearchFilter = new BatchJobSearchFilter();
		batchJobSearchFilter.setBatchJobUuids(Arrays.asList(uniqueId));
		Result<BatchJob> jobs = getStockManagementService().findBatchJobs(batchJobSearchFilter);
		return jobs.getData().isEmpty() ? null : jobs.getData().get(0);
	}
	
	@Override
	protected void delete(BatchJob delegate, String reason, RequestContext context) throws ResponseException {
		if (reason != null && reason.length() > 250) {
			throw new IllegalRequestException("Parameter reason can not exceed 250 characters");
		}
		if ("web service call".equals(reason)) {
			reason = null;
		}
		List<String> batchJobsToDelete = new ArrayList<>();
		batchJobsToDelete.add(delegate.getUuid());
		String ids = context.getParameter("ids");
		if (ids != null && StringUtils.isNotEmpty(ids)) {
			for (String id : ids.split(",")) {
				if (id.isEmpty())
					continue;
				if (id.length() > 38) {
					throw new IllegalRequestException("Id not recognized");
				}
				batchJobsToDelete.add(id);
			}
		}
		for (String uuid : batchJobsToDelete) {
			getStockManagementService().cancelBatchJob(uuid, reason);
		}
	}
	
	@Override
	protected PageableResult doSearch(RequestContext context) {
		if (context.getStartIndex() != null && context.getStartIndex() < 0) {
			throw new IllegalRequestException("startIndex must not be negative");
		}
		BatchJobSearchFilter filter = new BatchJobSearchFilter();
		filter.setIncludeVoided(context.getIncludeAll());
		filter.setStartIndex(context.getStartIndex());
		filter.setLimit(context.getLimit());
		filter.setBatchJobType(BatchJobType.Report);
		
		String param = context.getParameter("status");
		if (StringUtils.isNotBlank(param)) {
			List<BatchJobStatus> statusIds = new ArrayList<>();
			for (String status : param.split(",", 10)) {
				try {
					statusIds.add(BatchJobStatus.valueOf(status.trim()));
				}
				catch (IllegalArgumentException e) {
					throw new IllegalRequestException("Unknown status: " + status);
				}
			}
			filter.setBatchJobStatus(statusIds);
		}
		
		param = context.getParameter("locationScopeUuid");
		if (StringUtils.isNotBlank(param)) {
			Location location = Context.getLocationService().getLocationByUuid(param);
			if (location == null) {
				return emptyResult(context);
			}
			filter.setLocationScopeIds(Arrays.asList(location.getId()));
		}
		
		param = context.getParameter("dateCreatedMin");
		if (StringUtils.isNotBlank(param)) {
			Date date = (Date) ConversionUtil.convert(param, Date.class);
			if (date == null) {
				return emptyResult(context);
			}
			filter.setDateCreatedMin(date);
		}
		
		param = context.getParameter("dateCreatedMax");
		if (StringUtils.isNotBlank(param)) {
			Date date = (Date) ConversionUtil.convert(param, Date.class);
			if (date == null) {
				return emptyResult(context);
			}
			filter.setDateCreatedMax(date);
		}
		
		param = context.getParameter("completedDateMin");
		if (StringUtils.isNotBlank(param)) {
			Date date = (Date) ConversionUtil.convert(param, Date.class);
			if (date == null) {
				return emptyResult(context);
			}
			filter.setCompletedDateMin(date);
		}
		
		param = context.getParameter("completedDateMax");
		if (StringUtils.isNotBlank(param)) {
			Date date = (Date) ConversionUtil.convert(param, Date.class);
			if (date == null) {
				return emptyResult(context);
			}
			filter.setCompletedDateMax(date);
		}
		
		Result<BatchJob> result = getStockManagementService().findBatchJobs(filter);
		int start = context.getStartIndex() == null ? 0 : context.getStartIndex();
		Long total = result.getTotalRecordCount();
		boolean hasMore = total != null && start + result.getData().size() < total;
		return new AlreadyPaged<BatchJob>(context, result.getData(), hasMore, total);
	}
	
	@Override
	protected PageableResult doGetAll(RequestContext context) throws ResponseException {
		return doSearch(context);
	}
	
	@Override
	public BatchJob newDelegate() {
		return new BatchJob();
	}
	
	@Override
	public BatchJob save(BatchJob delegate) {
		// webservices.rest 3.2+ no longer runs the @Handler validator on REST saves
		validateDelegate(new BatchJobValidator(), delegate, "batchJob");
		return getStockManagementService().submitBatchJob(delegate);
	}
	
	@PropertySetter("batchJobType")
	public void setBatchJobType(BatchJob instance, String value) {
		instance.setBatchJobType(value == null ? null : BatchJobType.valueOf(value));
	}
	
	@PropertyGetter("display")
	public String getDisplayString(BatchJob job) {
		return job.getDescription() != null ? job.getDescription() : job.getUuid();
	}
	
	@PropertyGetter("owners")
	public List<BatchJobOwner> getOwners(BatchJob job) {
		return job.getBatchJobOwners() == null ? new ArrayList<>() : new ArrayList<>(job.getBatchJobOwners());
	}
	
	@Override
	public void purge(BatchJob delegate, RequestContext context) throws ResponseException {
		delete(delegate, null, context);
	}
	
	@Override
	public DelegatingResourceDescription getCreatableProperties() throws ResourceDoesNotSupportOperationException {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("batchJobType");
		description.addProperty("description");
		description.addProperty("parameters");
		return description;
	}
	
	@Override
	public DelegatingResourceDescription getUpdatableProperties() {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	public DelegatingResourceDescription getRepresentationDescription(Representation rep) {
		DelegatingResourceDescription d = new DelegatingResourceDescription();
		if (rep instanceof RefRepresentation) {
			d.addProperty("uuid");
			d.addProperty("display");
			d.addSelfLink();
			return d;
		}
		d.addProperty("uuid");
		d.addProperty("display");
		d.addProperty("batchJobType");
		d.addProperty("status");
		d.addProperty("description");
		d.addProperty("startTime");
		d.addProperty("endTime");
		d.addProperty("completedDate");
		d.addProperty("dateCreated");
		d.addProperty("creator", Representation.REF);
		d.addProperty("locationScope", Representation.REF);
		d.addProperty("cancelledBy", Representation.REF);
		d.addProperty("outputArtifactSize");
		d.addProperty("outputArtifactFileExt");
		d.addProperty("outputArtifactViewable");
		d.addProperty("owners", Representation.REF);
		if (rep instanceof DefaultRepresentation) {
			d.addSelfLink();
			d.addLink("full", ".?v=" + RestConstants.REPRESENTATION_FULL);
		} else if (rep instanceof FullRepresentation) {
			d.addProperty("parameters");
			d.addProperty("privilegeScope");
			d.addProperty("executionState");
			d.addProperty("exitMessage");
			d.addProperty("cancelReason");
			d.addProperty("cancelledDate");
			d.addProperty("expiration");
			d.addProperty("voided");
			d.addSelfLink();
		}
		return d;
	}
}
