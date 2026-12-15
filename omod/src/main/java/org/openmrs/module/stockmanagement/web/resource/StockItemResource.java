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
import io.swagger.models.properties.DateTimeProperty;
import io.swagger.models.properties.DecimalProperty;
import io.swagger.models.properties.IntegerProperty;
import io.swagger.models.properties.StringProperty;
import org.apache.commons.lang.StringUtils;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.dto.StockItemDTO;
import org.openmrs.module.stockmanagement.api.dto.StockItemPackagingUOMDTO;
import org.openmrs.module.stockmanagement.api.dto.StockItemReferenceDTO;
import org.openmrs.module.stockmanagement.api.StockSourceService;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockItemPackagingUOMSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;
import org.openmrs.module.stockmanagement.api.validator.StockItemDTOValidator;
import org.openmrs.module.webservices.rest.SimpleObject;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.openmrs.module.webservices.rest.web.annotation.PropertyGetter;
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
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Resource(name = RestConstants.VERSION_1 + "/" + ModuleConstants.MODULE_ID
        + "/stockitem", supportedClass = StockItemDTO.class, supportedOpenmrsVersions = { "1.9.*", "1.10.*", "1.11.*",
                "1.12.*", "2.*" })
public class StockItemResource extends ResourceBase<StockItemDTO> {
	
	@Override
	public StockItemDTO getByUniqueId(String uniqueId) {
		StockItem stockItem = getStockItemService().getStockItemByUuid(uniqueId);
		return stockItem == null ? null
		        : getStockItemDTOConverter().toStockItemDTOs(Collections.singletonList(stockItem)).get(0);
	}
	
	@Override
	protected void delete(StockItemDTO delegate, String reason, RequestContext context) throws ResponseException {
		throw new ResourceDoesNotSupportOperationException();
	}
	
	@Override
	protected PageableResult doSearch(RequestContext context) {
		Boolean isDrug = isDrugSearch(context);
		StockItemSearch.StockItemSearchBuilder search = StockItemSearch.builder().isDrug(isDrug)
		        .includeVoided(context.getIncludeAll());
		
		String param = context.getParameter("drugUuid");
		if (!StringUtils.isBlank(param)) {
			Drug drug = Context.getConceptService().getDrugByUuid(param);
			if (drug == null) {
				return emptyResult(context);
			}
			search.drug(drug);
		}
		
		param = context.getParameter("conceptUuid");
		if (!StringUtils.isBlank(param)) {
			Concept concept = Context.getConceptService().getConcept(param);
			if (concept == null) {
				return emptyResult(context);
			}
			search.concept(concept);
		}
		
		param = context.getParameter("categoryUuid");
		if (!StringUtils.isBlank(param)) {
			Concept concept = Context.getConceptService().getConcept(param);
			if (concept == null) {
				return emptyResult(context);
			}
			search.category(concept);
		}
		
		search.query(context.getParameter("q"));
		
		StockItemSearch stockItemSearch = search.build();
		int firstResult = getFirstResult(context);
		List<StockItem> stockItems = getStockItemService().getStockItems(stockItemSearch, firstResult, context.getLimit());
		// a page that is not full is the last one, so the total is known without a second search
		boolean lastPage = !stockItems.isEmpty() && stockItems.size() < context.getLimit();
		long totalCount = lastPage ? firstResult + stockItems.size()
		        : getStockItemService().countStockItems(stockItemSearch);
		return toAlreadyPaged(getStockItemDTOConverter().toStockItemDTOs(stockItems), totalCount, context);
	}
	
	private Boolean isDrugSearch(RequestContext context) {
		String isDrug = context.getParameter("isDrug");
		if (StringUtils.isBlank(isDrug))
			return null;
		return "true".equalsIgnoreCase(isDrug);
	}
	
	@Override
	protected PageableResult doGetAll(RequestContext context) throws ResponseException {
		return doSearch(context);
	}
	
	@Override
	public StockItemDTO newDelegate() {
		return new StockItemDTO();
	}
	
	@Override
	public StockItemDTO save(StockItemDTO delegate) {
		// webservices.rest 3.2+ no longer runs the @Handler validator on REST saves
		validateDelegate(new StockItemDTOValidator(), delegate, "stockItemDTO");
		StockItem stockItem = getStockItemService().saveStockItem(toStockItem(delegate));
		return getByUniqueId(stockItem.getUuid());
	}
	
	private StockItem toStockItem(StockItemDTO stockItemDTO) {
		StockItem stockItem;
		boolean isNew = stockItemDTO.getUuid() == null;
		if (isNew) {
			stockItem = new StockItem();
			if (!StringUtils.isBlank(stockItemDTO.getDrugUuid())) {
				Drug drug = Context.getConceptService().getDrugByUuid(stockItemDTO.getDrugUuid());
				if (drug == null) {
					throw badRequest("stockmanagement.stockitem.drugnoexist");
				}
				stockItem.setDrug(drug);
				stockItem.setIsDrug(true);
				stockItem.setConcept(drug.getConcept());
			} else if (!StringUtils.isBlank(stockItemDTO.getConceptUuid())) {
				Concept concept = Context.getConceptService().getConceptByUuid(stockItemDTO.getConceptUuid());
				if (concept == null) {
					throw badRequest("stockmanagement.stockitem.conceptnoexist");
				}
				stockItem.setIsDrug(false);
				stockItem.setConcept(concept);
			}
		} else {
			stockItem = getStockItemService().getStockItemByUuid(stockItemDTO.getUuid());
			if (stockItem == null) {
				throw badRequest("stockmanagement.stockitem.notexists");
			}
			if (stockItem.getIsDrug() == null) {
				stockItem.setIsDrug(stockItem.getDrug() != null);
			}
		}
		
		stockItem.setCommonName(stockItemDTO.getCommonName());
		stockItem.setAcronym(stockItemDTO.getAcronym());
		stockItem.setHasExpiration(stockItemDTO.getHasExpiration());
		stockItem.setExpiryNotice(stockItemDTO.getExpiryNotice());
		stockItem.setPreferredVendor(getPreferredVendor(stockItemDTO.getPreferredVendorUuid()));
		stockItem.setDispensingUnit(
		    getConcept(stockItemDTO.getDispensingUnitUuid(), "stockmanagement.stockitem.dispensingunitnoexist"));
		stockItem.setCategory(getConcept(stockItemDTO.getCategoryUuid(), "stockmanagement.stockitem.categorynoexist"));
		
		if (!isNew) {
			if (!StringUtils.isBlank(stockItemDTO.getPurchasePriceUoMUuid()) && stockItemDTO.getPurchasePrice() != null) {
				stockItem.setPurchasePriceUoM(getPackagingUnit(stockItemDTO.getPurchasePriceUoMUuid(),
				    "stockmanagement.stockitem.purchasepriceuomnoexist"));
				stockItem.setPurchasePrice(stockItemDTO.getPurchasePrice());
			} else {
				stockItem.setPurchasePrice(null);
				stockItem.setPurchasePriceUoM(null);
			}
			
			if (!StringUtils.isBlank(stockItemDTO.getReorderLevelUoMUuid()) && stockItemDTO.getReorderLevel() != null) {
				stockItem.setReorderLevelUOM(getPackagingUnit(stockItemDTO.getReorderLevelUoMUuid(),
				    "stockmanagement.stockitem.reorderleveluomnoexist"));
				stockItem.setReorderLevel(stockItemDTO.getReorderLevel());
			} else {
				stockItem.setReorderLevel(null);
				stockItem.setReorderLevelUOM(null);
			}
			
			stockItem.setDispensingUnitPackagingUoM(getPackagingUnit(stockItemDTO.getDispensingUnitPackagingUoMUuid(),
			    "stockmanagement.stockitem.dispensingunituomnoexist"));
			stockItem.setDefaultStockOperationsUoM(getPackagingUnit(stockItemDTO.getDefaultStockOperationsUoMUuid(),
			    "stockmanagement.stockitem.defaultstockoperationsuomnoexist"));
		}
		return stockItem;
	}
	
	// Choosing a preferred vendor is part of editing a stock item, so it needs no stock source
	// privilege of its own.
	private StockSource getPreferredVendor(String uuid) {
		if (StringUtils.isBlank(uuid)) {
			return null;
		}
		StockSource stockSource;
		try {
			Context.addProxyPrivilege(Privileges.APP_STOCKMANAGEMENT_STOCKSOURCES);
			stockSource = Context.getService(StockSourceService.class).getStockSourceByUuid(uuid);
		}
		finally {
			Context.removeProxyPrivilege(Privileges.APP_STOCKMANAGEMENT_STOCKSOURCES);
		}
		if (stockSource == null) {
			throw badRequest("stockmanagement.stockitem.preferredvendornoexist");
		}
		return stockSource;
	}
	
	private Concept getConcept(String uuid, String missingMessageKey) {
		if (StringUtils.isBlank(uuid)) {
			return null;
		}
		Concept concept = Context.getConceptService().getConceptByUuid(uuid);
		if (concept == null) {
			throw badRequest(missingMessageKey);
		}
		return concept;
	}
	
	private StockItemPackagingUOM getPackagingUnit(String uuid, String missingMessageKey) {
		if (StringUtils.isBlank(uuid)) {
			return null;
		}
		StockItemPackagingUOM packagingUnit = getStockItemService().getStockItemPackagingUOMByUuid(uuid);
		if (packagingUnit == null) {
			throw badRequest(missingMessageKey);
		}
		return packagingUnit;
	}
	
	@Override
	public void purge(StockItemDTO delegate, RequestContext context) throws ResponseException {
		delete(delegate, null, context);
	}
	
	@PropertySetter("purchasePrice")
	public void setPurchasePrice(StockItemDTO instance, Double value) {
		if (value == null) {
			instance.setPurchasePrice(null);
		} else {
			instance.setPurchasePrice(BigDecimal.valueOf(value));
		}
	}
	
	@PropertySetter("reorderLevel")
	public void setReorderLevel(StockItemDTO instance, Double value) {
		if (value == null) {
			instance.setReorderLevel(null);
		} else {
			instance.setReorderLevel(BigDecimal.valueOf(value));
		}
	}
	
	@Override
	public DelegatingResourceDescription getCreatableProperties() throws ResourceDoesNotSupportOperationException {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("drugUuid");
		description.addProperty("conceptUuid");
		description.addProperty("hasExpiration");
		description.addProperty("preferredVendorUuid");
		description.addProperty("dispensingUnitUuid");
		description.addProperty("categoryUuid");
		description.addProperty("commonName");
		description.addProperty("acronym");
		description.addProperty("expiryNotice");
		return description;
	}
	
	@Override
	public DelegatingResourceDescription getUpdatableProperties() {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("hasExpiration");
		description.addProperty("preferredVendorUuid");
		description.addProperty("purchasePrice");
		description.addProperty("purchasePriceUoMUuid");
		description.addProperty("dispensingUnitUuid");
		description.addProperty("dispensingUnitPackagingUoMUuid");
		description.addProperty("defaultStockOperationsUoMUuid");
		description.addProperty("categoryUuid");
		description.addProperty("commonName");
		description.addProperty("acronym");
		description.addProperty("reorderLevel");
		description.addProperty("reorderLevelUoMUuid");
		description.addProperty("expiryNotice");
		return description;
	}
	
	@Override
	public DelegatingResourceDescription getRepresentationDescription(Representation rep) {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			description.addProperty("uuid");
			description.addProperty("drugUuid");
			description.addProperty("drugName");
			description.addProperty("conceptUuid");
			description.addProperty("conceptName");
			description.addProperty("hasExpiration");
			description.addProperty("preferredVendorUuid");
			description.addProperty("preferredVendorName");
			description.addProperty("purchasePrice");
			description.addProperty("purchasePriceUoMUuid");
			description.addProperty("purchasePriceUoMName");
			description.addProperty("purchasePriceUoMFactor");
			description.addProperty("dispensingUnitName");
			description.addProperty("dispensingUnitUuid");
			description.addProperty("dispensingUnitPackagingUoMUuid");
			description.addProperty("dispensingUnitPackagingUoMName");
			description.addProperty("dispensingUnitPackagingUoMFactor");
			description.addProperty("defaultStockOperationsUoMUuid");
			description.addProperty("defaultStockOperationsUoMName");
			description.addProperty("defaultStockOperationsUoMFactor");
			description.addProperty("categoryUuid");
			description.addProperty("categoryName");
			description.addProperty("commonName");
			description.addProperty("acronym");
			description.addProperty("reorderLevel");
			description.addProperty("reorderLevelUoMUuid");
			description.addProperty("reorderLevelUoMName");
			description.addProperty("reorderLevelUoMFactor");
			description.addProperty("dateCreated");
			description.addProperty("creatorGivenName");
			description.addProperty("creatorFamilyName");
			description.addProperty("voided");
			description.addProperty("expiryNotice");
		}
		
		if (rep instanceof DefaultRepresentation) {
			description.addLink("full", ".?v=" + RestConstants.REPRESENTATION_FULL);
		}
		
		if (rep instanceof FullRepresentation) {
			description.addProperty("permission");
			description.addProperty("packagingUnits");
			description.addProperty("references");
			description.addSelfLink();
		}
		
		if (rep instanceof RefRepresentation) {
			description.addProperty("uuid");
			description.addProperty("drugUuid");
			description.addProperty("drugName");
			description.addProperty("conceptUuid");
			description.addProperty("conceptName");
		}
		
		return description;
	}
	
	@PropertyGetter("packagingUnits")
	public Collection<StockItemPackagingUOMDTO> getStockOperationItems(StockItemDTO stockItemDTO) {
		if (stockItemDTO.getStockItemPackagingUOMs() != null)
			return stockItemDTO.getStockItemPackagingUOMs();
		return getStockItemDTOConverter().toStockItemPackagingUOMDTOs(
		    getStockItemService().getStockItemPackagingUOMs(
		        StockItemPackagingUOMSearch.builder().stockItemIds(Collections.singletonList(stockItemDTO.getId())).build()),
		    false);
	}
	
	@PropertyGetter("references")
	public Collection<StockItemReferenceDTO> getStockItemReferences(StockItemDTO stockItemDTO) {
		StockItem stockItem = getStockItemService().getStockItemByUuid(stockItemDTO.getUuid());
		StockItemReferenceResource stockItemReferenceResource = new StockItemReferenceResource();
		return getStockItemService().getStockItemReferences(stockItem).stream().map(stockItemReferenceResource::convertToDTO)
		        .collect(Collectors.toList());
	}
	
	@PropertyGetter("permission")
	public SimpleObject getPermission(StockItemDTO stockItemDTO) {
		SimpleObject simpleObject = new SimpleObject();
		simpleObject.add("canView", true);
		boolean canEdit = Context.getAuthenticatedUser().hasPrivilege(Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE);
		simpleObject.add("canEdit", canEdit);
		return simpleObject;
	}
	
	@Override
	public Model getGETModel(Representation rep) {
		ModelImpl modelImpl = (ModelImpl) super.getGETModel(rep);
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			modelImpl.property("uuid", new StringProperty()).property("drugUuid", new StringProperty())
			        .property("drugName", new StringProperty()).property("conceptUuid", new StringProperty())
			        .property("conceptName", new StringProperty()).property("hasExpiration", new BooleanProperty())
			        .property("preferredVendorUuid", new StringProperty())
			        .property("preferredVendorName", new StringProperty()).property("purchasePrice", new DecimalProperty())
			        .property("purchasePriceUoMUuid", new StringProperty())
			        .property("purchasePriceUoMName", new StringProperty())
			        .property("purchasePriceUoMFactor", new DecimalProperty())
			        .property("dispensingUnitName", new StringProperty())
			        .property("dispensingUnitUuid", new StringProperty())
			        .property("dispensingUnitPackagingUoMUuid", new StringProperty())
			        .property("dispensingUnitPackagingUoMName", new StringProperty())
			        .property("dispensingUnitPackagingUoMFactor", new DecimalProperty())
			        .property("defaultStockOperationsUoMUuid", new StringProperty())
			        .property("defaultStockOperationsUoMName", new StringProperty())
			        .property("defaultStockOperationsUoMFactor", new DecimalProperty())
			        .property("categoryUuid", new StringProperty()).property("categoryName", new StringProperty())
			        .property("dateCreated", new DateTimeProperty()).property("creatorGivenName", new StringProperty())
			        .property("creatorFamilyName", new StringProperty()).property("voided", new BooleanProperty())
			        .property("commonName", new StringProperty()).property("acronym", new StringProperty())
			        .property("reorderLevel", new DecimalProperty()).property("reorderLevelUoMUuid", new StringProperty())
			        .property("reorderLevelUoMName", new StringProperty())
			        .property("reorderLevelUoMFactor", new DecimalProperty())
			        .property("expiryNotice", new IntegerProperty());
		}
		if (rep instanceof DefaultRepresentation) {}
		
		if (rep instanceof FullRepresentation) {}
		
		if (rep instanceof RefRepresentation) {
			modelImpl.property("uuid", new StringProperty()).property("drugUuid", new StringProperty())
			        .property("drugName", new StringProperty()).property("conceptUuid", new StringProperty())
			        .property("conceptName", new StringProperty());
		}
		
		return modelImpl;
	}
	
}
