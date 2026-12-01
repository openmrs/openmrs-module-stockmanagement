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
import io.swagger.models.properties.ArrayProperty;
import io.swagger.models.properties.BooleanProperty;
import io.swagger.models.properties.ObjectProperty;
import io.swagger.models.properties.StringProperty;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.model.LocationType;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.webservices.rest.SimpleObject;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.openmrs.module.webservices.rest.web.annotation.PropertyGetter;
import org.openmrs.module.webservices.rest.web.annotation.Resource;
import org.openmrs.module.webservices.rest.web.representation.Representation;
import org.openmrs.module.webservices.rest.web.representation.DefaultRepresentation;
import org.openmrs.module.webservices.rest.web.representation.FullRepresentation;
import org.openmrs.module.webservices.rest.web.representation.RefRepresentation;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.DelegatingResourceDescription;
import org.openmrs.module.webservices.rest.web.response.ResourceDoesNotSupportOperationException;
import org.openmrs.module.webservices.rest.web.response.ResponseException;

import java.util.List;
import java.util.ArrayList;

@Resource(name = RestConstants.VERSION_1 + "/" + ModuleConstants.MODULE_ID
        + "/stockoperationtype", supportedClass = StockOperationType.class, supportedOpenmrsVersions = { "1.9.*", "1.10.*",
                "1.11.*", "1.12.*", "2.*" })
public class StockOperationTypeResource extends ResourceBase<StockOperationType> {
	
	@Override
	public StockOperationType getByUniqueId(String uniqueId) {
		return getStockManagementService().getStockOperationTypeByType(uniqueId);
	}
	
	@Override
	protected String getUniqueId(StockOperationType delegate) {
		return delegate.getOperationType();
	}
	
	@Override
	protected void delete(StockOperationType delegate, String reason, RequestContext context) throws ResponseException {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	protected PageableResult doSearch(RequestContext context) {
		return doGetAll(context);
	}
	
	@Override
	protected PageableResult doGetAll(RequestContext context) throws ResponseException {
		List<StockOperationType> operationTypes = getStockManagementService().getAllStockOperationTypes();
		return toAlreadyPaged(operationTypes, context);
	}
	
	@Override
	public StockOperationType newDelegate() {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	public StockOperationType save(StockOperationType delegate) {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	public void purge(StockOperationType delegate, RequestContext context) throws ResponseException {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@PropertyGetter("hasSource")
	public boolean getHasSource(StockOperationType stockOperationType) {
		return stockOperationType.getProcessor().getHasSource();
	}
	
	@PropertyGetter("sourceType")
	public LocationType getSourceType(StockOperationType stockOperationType) {
		return stockOperationType.getProcessor().getSourceType();
	}
	
	@PropertyGetter("hasDestination")
	public boolean getHasDestination(StockOperationType stockOperationType) {
		return stockOperationType.getProcessor().getHasDestination();
	}
	
	@PropertyGetter("destinationType")
	public LocationType getDestinationType(StockOperationType stockOperationType) {
		return stockOperationType.getProcessor().getDestinationType();
	}
	
	@PropertyGetter("availableWhenReserved")
	public boolean getAvailableWhenReserved(StockOperationType stockOperationType) {
		return stockOperationType.getProcessor().getAvailableWhenReserved();
	}
	
	@PropertyGetter("allowExpiredBatchNumbers")
	public boolean getAllowExpiredBatchNumbers(StockOperationType stockOperationType) {
		return stockOperationType.getProcessor().getAllowExpiredBatchNumbers();
	}
	
	@PropertyGetter("stockOperationTypeLocationScopes")
	public List<SimpleObject> getStockOperationTypeLocationScopes(StockOperationType stockOperationType) {
		List<SimpleObject> scopes = new ArrayList<>();
		for (String tag : stockOperationType.getProcessor().getSourceLocationTags()) {
			scopes.add(new SimpleObject().add("locationTag", tag).add("isSource", true).add("isDestination", false));
		}
		for (String tag : stockOperationType.getProcessor().getDestinationLocationTags()) {
			scopes.add(new SimpleObject().add("locationTag", tag).add("isSource", false).add("isDestination", true));
		}
		return scopes;
	}
	
	@Override
	public DelegatingResourceDescription getRepresentationDescription(Representation rep) {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			description.addProperty("name");
			description.addProperty("operationType");
			description.addProperty("hasSource");
			description.addProperty("sourceType");
			description.addProperty("hasDestination");
			description.addProperty("destinationType");
			description.addProperty("availableWhenReserved");
			description.addProperty("allowExpiredBatchNumbers");
			description.addProperty("stockOperationTypeLocationScopes");
		}
		
		if (rep instanceof DefaultRepresentation) {
			description.addLink("full", ".?v=" + RestConstants.REPRESENTATION_FULL);
		}
		
		if (rep instanceof FullRepresentation) {
			description.addSelfLink();
		}
		
		if (rep instanceof RefRepresentation) {
			description.addProperty("operationType");
			description.addProperty("name");
		}
		
		return description;
	}
	
	@Override
	public Model getGETModel(Representation rep) {
		ModelImpl modelImpl = (ModelImpl) super.getGETModel(rep);
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			modelImpl.property("name", new StringProperty()).property("operationType", new StringProperty())
			        .property("hasSource", new BooleanProperty()).property("sourceType", new StringProperty())
			        .property("hasDestination", new BooleanProperty()).property("destinationType", new StringProperty())
			        .property("availableWhenReserved", new BooleanProperty())
			        .property("allowExpiredBatchNumbers", new BooleanProperty()).property("stockOperationTypeLocationScopes",
			            new ArrayProperty(new ObjectProperty().property("locationTag", new StringProperty())
			                    .property("isSource", new BooleanProperty())
			                    .property("isDestination", new BooleanProperty())));
		}
		if (rep instanceof DefaultRepresentation) {}
		
		if (rep instanceof FullRepresentation) {
			
		}
		
		if (rep instanceof RefRepresentation) {
			modelImpl.property("operationType", new StringProperty()).property("name", new StringProperty());
		}
		
		return modelImpl;
	}
}
