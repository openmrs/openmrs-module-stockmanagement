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

import io.swagger.models.Model;
import io.swagger.models.ModelImpl;
import io.swagger.models.properties.RefProperty;
import io.swagger.models.properties.StringProperty;
import org.apache.commons.lang.StringUtils;
import org.openmrs.Concept;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.StockSourceService;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockSourceSearch;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.openmrs.module.webservices.rest.web.annotation.Resource;
import org.openmrs.module.webservices.rest.web.representation.Representation;
import org.openmrs.module.webservices.rest.web.representation.DefaultRepresentation;
import org.openmrs.module.webservices.rest.web.representation.FullRepresentation;
import org.openmrs.module.webservices.rest.web.representation.RefRepresentation;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.DelegatingResourceDescription;
import org.openmrs.module.webservices.rest.web.resource.impl.NeedsPaging;
import org.openmrs.module.webservices.rest.web.response.ResourceDoesNotSupportOperationException;
import org.openmrs.module.webservices.rest.web.response.ResponseException;

@Resource(name = RestConstants.VERSION_1 + "/" + ModuleConstants.MODULE_ID
        + "/stocksource", supportedClass = StockSource.class, supportedOpenmrsVersions = { "1.9.*", "1.10.*", "1.11.*",
                "1.12.*", "2.*" })
public class StockSourceResource extends ResourceBase<StockSource> {
	
	private StockSourceService getStockSourceService() {
		return Context.getService(StockSourceService.class);
	}
	
	@Override
	public StockSource getByUniqueId(String uniqueId) {
		return getStockSourceService().getStockSourceByUuid(uniqueId);
	}
	
	/**
	 * Voids the stock source, and any others whose uuids are listed in the "ids" parameter.
	 */
	@Override
	protected void delete(StockSource delegate, String reason, RequestContext context) throws ResponseException {
		StockSourceService service = getStockSourceService();
		service.voidStockSource(delegate, reason);
		for (String uuid : StringUtils.split(StringUtils.defaultString(context.getParameter("ids")), ',')) {
			StockSource stockSource = service.getStockSourceByUuid(uuid);
			if (stockSource != null) {
				service.voidStockSource(stockSource, reason);
			}
		}
	}
	
	@Override
	protected PageableResult doSearch(RequestContext context) {
		StockSourceSearch.StockSourceSearchBuilder search = StockSourceSearch.builder().query(context.getParameter("q"))
		        .includeVoided(context.getIncludeAll());
		
		String sourceTypeUuid = context.getParameter("sourceTypeUuid");
		if (StringUtils.isNotBlank(sourceTypeUuid)) {
			Concept sourceType = Context.getConceptService().getConceptByUuid(sourceTypeUuid);
			if (sourceType == null) {
				return emptyResult(context);
			}
			search.sourceType(sourceType);
		}
		return new NeedsPaging<>(getStockSourceService().getStockSources(search.build()), context);
	}
	
	@Override
	protected PageableResult doGetAll(RequestContext context) throws ResponseException {
		StockSourceSearch search = StockSourceSearch.builder().includeVoided(context.getIncludeAll()).build();
		return toAlreadyPaged(getStockSourceService().getStockSources(search), context);
	}
	
	@Override
	public StockSource newDelegate() {
		return new StockSource();
	}
	
	@Override
	public StockSource save(StockSource delegate) {
		return getStockSourceService().saveStockSource(delegate);
	}
	
	@Override
	public void purge(StockSource delegate, RequestContext context) throws ResponseException {
		delete(delegate, null, context);
	}
	
	@Override
	public DelegatingResourceDescription getCreatableProperties() throws ResourceDoesNotSupportOperationException {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("name");
		description.addProperty("acronym");
		description.addProperty("sourceType");
		return description;
	}
	
	@Override
	public DelegatingResourceDescription getUpdatableProperties() {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("name");
		description.addProperty("acronym");
		description.addProperty("sourceType");
		return description;
	}
	
	@Override
	public DelegatingResourceDescription getRepresentationDescription(Representation rep) {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			description.addProperty("uuid");
			description.addProperty("name");
			description.addProperty("acronym");
		}
		
		if (rep instanceof DefaultRepresentation) {
			description.addProperty("sourceType", Representation.REF);
			description.addLink("full", ".?v=" + RestConstants.REPRESENTATION_FULL);
		}
		
		if (rep instanceof FullRepresentation) {
			description.addProperty("sourceType", Representation.DEFAULT);
			description.addSelfLink();
		}
		
		if (rep instanceof RefRepresentation) {
			description.addProperty("uuid");
			description.addProperty("name");
		}
		
		return description;
	}
	
	@Override
	public Model getGETModel(Representation rep) {
		ModelImpl modelImpl = (ModelImpl) super.getGETModel(rep);
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			modelImpl.property("uuid", new StringProperty()).property("name", new StringProperty()).property("acronym",
			    new StringProperty());
		}
		if (rep instanceof DefaultRepresentation) {
			modelImpl.property("sourceType", new RefProperty("#/definitions/ConceptGetRef"));
		}
		
		if (rep instanceof FullRepresentation) {
			modelImpl.property("sourceType", new RefProperty("#/definitions/ConceptGet"));
		}
		
		if (rep instanceof RefRepresentation) {
			modelImpl.property("uuid", new StringProperty()).property("name", new StringProperty());
		}
		
		return modelImpl;
	}
	
}
