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

import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.reporting.Report;
import org.openmrs.module.stockmanagement.api.reporting.ReportGenerator;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.openmrs.module.webservices.rest.web.annotation.PropertyGetter;
import org.openmrs.module.webservices.rest.web.annotation.Resource;
import org.openmrs.module.webservices.rest.web.representation.DefaultRepresentation;
import org.openmrs.module.webservices.rest.web.representation.FullRepresentation;
import org.openmrs.module.webservices.rest.web.representation.RefRepresentation;
import org.openmrs.module.webservices.rest.web.representation.Representation;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.AlreadyPaged;
import org.openmrs.module.webservices.rest.web.resource.impl.DelegatingResourceDescription;
import org.openmrs.module.webservices.rest.web.response.ResourceDoesNotSupportOperationException;
import org.openmrs.module.webservices.rest.web.response.ResponseException;
import org.openmrs.module.webservices.rest.web.response.IllegalRequestException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Resource(name = RestConstants.VERSION_1 + "/" + ModuleConstants.MODULE_ID
        + "/report", supportedClass = Report.class, supportedOpenmrsVersions = { "1.9.*", "1.10.*", "1.11.*", "1.12.*",
                "2.*" })
public class ReportResource extends ResourceBase<Report> {
	
	@Override
	public Report getByUniqueId(String uniqueId) {
		Optional<Report> report = Report.getAllReports().stream().filter(p -> p.getUuid().equals(uniqueId)).findAny();
		return report.isPresent() ? report.get() : null;
	}
	
	@Override
	protected void delete(Report delegate, String reason, RequestContext context) throws ResponseException {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	protected PageableResult doSearch(RequestContext context) {
		return doGetAll(context);
	}
	
	@Override
	public Report newDelegate() {
		return new Report<ReportGenerator>();
	}
	
	@Override
	public Report save(Report delegate) {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	public void purge(Report delegate, RequestContext context) throws ResponseException {
		delete(delegate, null, context);
	}
	
	@Override
	protected PageableResult doGetAll(RequestContext context) throws ResponseException {
		if (context.getStartIndex() != null && context.getStartIndex() < 0) {
			throw new IllegalRequestException("startIndex must not be negative");
		}
		List<Report> all = getStockManagementService().getReports();
		int start = context.getStartIndex() == null ? 0 : context.getStartIndex();
		int limit = context.getLimit();
		int from = Math.min(start, all.size());
		int to = Math.min(from + limit, all.size());
		return new AlreadyPaged<Report>(context, new ArrayList<>(all.subList(from, to)), to < all.size(), (long) all.size());
	}
	
	@PropertyGetter("display")
	public String getDisplayString(Report report) {
		return report.getName();
	}
	
	@Override
	public DelegatingResourceDescription getRepresentationDescription(Representation rep) {
		DelegatingResourceDescription d = new DelegatingResourceDescription();
		d.addProperty("uuid");
		d.addProperty("display");
		if (!(rep instanceof RefRepresentation)) {
			d.addProperty("order");
			d.addProperty("name");
			d.addProperty("systemName");
			d.addProperty("parameters");
		}
		if (rep instanceof DefaultRepresentation) {
			d.addSelfLink();
			d.addLink("full", ".?v=" + RestConstants.REPRESENTATION_FULL);
		} else if (rep instanceof FullRepresentation) {
			d.addSelfLink();
		}
		return d;
	}
}
