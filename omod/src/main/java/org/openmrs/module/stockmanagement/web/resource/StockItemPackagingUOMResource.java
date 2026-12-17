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
import io.swagger.models.properties.BooleanProperty;
import io.swagger.models.properties.DecimalProperty;
import io.swagger.models.properties.StringProperty;
import org.apache.commons.lang.StringUtils;
import org.openmrs.Concept;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.dto.StockItemPackagingUOMDTO;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.search.StockItemPackagingUOMSearch;
import org.openmrs.module.stockmanagement.api.validator.StockItemPackagingUOMValidator;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.openmrs.module.webservices.rest.web.annotation.PropertySetter;
import org.openmrs.module.webservices.rest.web.annotation.Resource;
import org.openmrs.module.webservices.rest.web.representation.Representation;
import org.openmrs.module.webservices.rest.web.representation.DefaultRepresentation;
import org.openmrs.module.webservices.rest.web.representation.FullRepresentation;
import org.openmrs.module.webservices.rest.web.representation.RefRepresentation;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.DelegatingResourceDescription;
import org.openmrs.module.webservices.rest.web.response.ResourceDoesNotSupportOperationException;
import org.openmrs.module.webservices.rest.web.response.ResponseException;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@Resource(name = RestConstants.VERSION_1 + "/" + ModuleConstants.MODULE_ID
        + "/stockitempackaginguom", supportedClass = StockItemPackagingUOMDTO.class, supportedOpenmrsVersions = { "1.9.*",
                "1.10.*", "1.11.*", "1.12.*", "2.*" })
public class StockItemPackagingUOMResource extends ResourceBase<StockItemPackagingUOMDTO> {
	
	@Override
	public StockItemPackagingUOMDTO getByUniqueId(String uniqueId) {
		List<StockItemPackagingUOM> packagingUnits = getStockItemService().getStockItemPackagingUOMs(
		    StockItemPackagingUOMSearch.builder().uuids(Collections.singletonList(uniqueId)).build());
		return packagingUnits.isEmpty() ? null
		        : getStockItemDTOConverter().toStockItemPackagingUOMDTOs(packagingUnits, false).get(0);
	}
	
	@Override
	protected void delete(StockItemPackagingUOMDTO delegate, String reason, RequestContext context)
	        throws ResponseException {
		getStockItemService()
		        .voidStockItemPackagingUOM(getStockItemService().getStockItemPackagingUOMByUuid(delegate.getUuid()), reason);
	}
	
	@Override
	protected PageableResult doSearch(RequestContext context) {
		StockItemPackagingUOMSearch.StockItemPackagingUOMSearchBuilder search = StockItemPackagingUOMSearch.builder()
		        .includeVoided(context.getIncludeAll());
		String param = context.getParameter("stockItemUuid");
		if (StringUtils.isNotBlank(param)) {
			search.stockItemUuids(Collections.singletonList(param));
		}
		StockItemPackagingUOMSearch packagingUnitSearch = search.build();
		List<StockItemPackagingUOM> packagingUnits = getStockItemService().getStockItemPackagingUOMs(packagingUnitSearch,
		    getFirstResult(context), context.getLimit());
		return toAlreadyPaged(getStockItemDTOConverter().toStockItemPackagingUOMDTOs(packagingUnits, false),
		    getStockItemService().countStockItemPackagingUOMs(packagingUnitSearch), context);
	}
	
	@Override
	protected PageableResult doGetAll(RequestContext context) throws ResponseException {
		return doSearch(context);
	}
	
	@Override
	public StockItemPackagingUOMDTO newDelegate() {
		return new StockItemPackagingUOMDTO();
	}
	
	@Override
	public StockItemPackagingUOMDTO save(StockItemPackagingUOMDTO delegate) {
		// webservices.rest 3.2+ no longer runs the @Handler validator on REST saves
		validateDelegate(new StockItemPackagingUOMValidator(), delegate, "stockItemPackagingUOMDTO");
		StockItemPackagingUOM stockItemPackagingUOM = getStockItemService()
		        .saveStockItemPackagingUOM(toStockItemPackagingUOM(delegate));
		return getByUniqueId(stockItemPackagingUOM.getUuid());
	}
	
	private StockItemPackagingUOM toStockItemPackagingUOM(StockItemPackagingUOMDTO dto) {
		StockItemPackagingUOM stockItemPackagingUOM;
		if (dto.getUuid() != null) {
			stockItemPackagingUOM = getStockItemService().getStockItemPackagingUOMByUuid(dto.getUuid());
			if (stockItemPackagingUOM == null) {
				throw badRequest("stockmanagement.stockitempackagingunit.notexists");
			}
		} else {
			stockItemPackagingUOM = new StockItemPackagingUOM();
			StockItem stockItem = getStockItemService().getStockItemByUuid(dto.getStockItemUuid());
			if (stockItem == null) {
				throw badRequest("stockmanagement.stockitem.notexists");
			}
			stockItemPackagingUOM.setStockItem(stockItem);
		}
		
		Concept concept = Context.getConceptService().getConceptByUuid(dto.getPackagingUomUuid());
		if (concept == null) {
			throw badRequest("stockmanagement.stockitempackagingunit.packaginguomnotexist");
		}
		stockItemPackagingUOM.setPackagingUom(concept);
		stockItemPackagingUOM.setFactor(dto.getFactor());
		return stockItemPackagingUOM;
	}
	
	@Override
	public void purge(StockItemPackagingUOMDTO delegate, RequestContext context) throws ResponseException {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	public DelegatingResourceDescription getCreatableProperties() throws ResourceDoesNotSupportOperationException {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("factor");
		description.addProperty("packagingUomUuid");
		description.addProperty("stockItemUuid");
		return description;
	}
	
	@Override
	public DelegatingResourceDescription getUpdatableProperties() {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("uuid");
		description.addProperty("factor");
		description.addProperty("packagingUomUuid");
		description.addProperty("stockItemUuid");
		return description;
	}
	
	@Override
	public DelegatingResourceDescription getRepresentationDescription(Representation rep) {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			description.addProperty("uuid");
			description.addProperty("factor");
			description.addProperty("packagingUomUuid");
			description.addProperty("packagingUomName");
			description.addProperty("stockItemUuid");
			description.addProperty("isDefaultStockOperationsUoM");
			description.addProperty("isDispensingUnit");
			
		}
		
		if (rep instanceof DefaultRepresentation) {
			description.addLink("full", ".?v=" + RestConstants.REPRESENTATION_FULL);
		}
		
		if (rep instanceof FullRepresentation) {
			description.addSelfLink();
		}
		
		if (rep instanceof RefRepresentation) {
			description.addProperty("uuid");
			description.addProperty("packagingUomName");
			
		}
		
		return description;
	}
	
	@PropertySetter("factor")
	public void setFactor(StockItemPackagingUOMDTO instance, Double value) {
		if (value == null) {
			instance.setFactor(null);
		} else {
			instance.setFactor(BigDecimal.valueOf(value));
		}
	}
	
	@Override
	public Model getGETModel(Representation rep) {
		ModelImpl modelImpl = (ModelImpl) super.getGETModel(rep);
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			modelImpl.property("uuid", new StringProperty()).property("factor", new DecimalProperty())
			        .property("packagingUomUuid", new StringProperty()).property("packagingUomName", new StringProperty())
			        .property("stockItemUuid", new StringProperty())
			        .property("isDefaultStockOperationsUoM", new BooleanProperty())
			        .property("isDispensingUnit", new BooleanProperty());
		}
		if (rep instanceof DefaultRepresentation) {}
		
		if (rep instanceof FullRepresentation) {}
		
		if (rep instanceof RefRepresentation) {
			modelImpl.property("uuid", new StringProperty()).property("packagingUomName", new StringProperty());
			;
		}
		
		return modelImpl;
	}
	
}
