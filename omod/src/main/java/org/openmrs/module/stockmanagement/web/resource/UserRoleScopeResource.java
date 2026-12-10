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
import io.swagger.models.properties.DateTimeProperty;
import io.swagger.models.properties.StringProperty;
import org.apache.commons.lang.StringUtils;
import org.openmrs.Location;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.APIException;
import org.openmrs.api.LocationService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.StockManagementException;
import org.openmrs.module.stockmanagement.api.UserRoleScopeService;
import org.openmrs.module.stockmanagement.api.dto.Result;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeDTO;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeLocationDTO;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeOperationTypeDTO;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.openmrs.module.stockmanagement.api.validator.UserRoleScopeDTOValidator;
import org.openmrs.module.webservices.rest.SimpleObject;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.openmrs.module.webservices.rest.web.annotation.PropertyGetter;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Resource(name = RestConstants.VERSION_1 + "/" + ModuleConstants.MODULE_ID
        + "/userrolescope", supportedClass = UserRoleScopeDTO.class, supportedOpenmrsVersions = { "1.9.*", "1.10.*",
                "1.11.*", "1.12.*", "2.*" })
public class UserRoleScopeResource extends ResourceBase<UserRoleScopeDTO> {
	
	@Override
	public UserRoleScopeDTO getByUniqueId(String uniqueId) {
		UserRoleScope scope = getUserRoleScopeService().getUserRoleScopeByUuid(uniqueId);
		if (scope == null || Boolean.TRUE.equals(scope.getVoided())) {
			return null;
		}
		return toDTO(scope, Context.getLocationService().getAllLocations(true));
	}
	
	@Override
	protected void delete(UserRoleScopeDTO delegate, String reason, RequestContext context) throws ResponseException {
		if (reason != null && reason.length() > 250) {
			throw new IllegalRequestException("Parameter reason can not exceed 250 characters");
		}
		List<String> userRoleScopesToDelete = new ArrayList<>();
		userRoleScopesToDelete.add(delegate.getUuid());
		String ids = context.getParameter("ids");
		if (ids != null && StringUtils.isNotEmpty(ids)) {
			for (String id : ids.split(",")) {
				if (id.isEmpty())
					continue;
				if (id.length() > 38) {
					throw new IllegalRequestException("Id not recognized");
				}
				userRoleScopesToDelete.add(id);
			}
		}
		UserRoleScopeService service = getUserRoleScopeService();
		for (String uuid : userRoleScopesToDelete) {
			UserRoleScope scope = service.getUserRoleScopeByUuid(uuid);
			if (scope != null && !Boolean.TRUE.equals(scope.getVoided())) {
				service.voidUserRoleScope(scope, reason);
			}
		}
	}
	
	@Override
	protected PageableResult doSearch(RequestContext context) {
		String q = nullIfEmpty(context.getRequest().getParameter("q"));
		String locationUuid = nullIfEmpty(context.getRequest().getParameter("locationUuid"));
		String operationType = nullIfEmpty(context.getRequest().getParameter("operationType"));
		
		UserRoleScopeSearch.UserRoleScopeSearchBuilder search = UserRoleScopeSearch.builder();
		
		if (locationUuid != null) {
			Location location = Context.getLocationService().getLocationByUuid(locationUuid);
			if (location == null)
				return emptyResult(context);
			search.location(location);
		}
		
		if (operationType != null) {
			StockOperationType stockOperationType = StockOperationType.fromOperationType(operationType);
			if (stockOperationType == null)
				return emptyResult(context);
			search.operationType(stockOperationType);
		}
		
		if (q != null)
			search.query(q);
		
		UserRoleScopeSearch scopeSearch = search.build();
		UserRoleScopeService service = getUserRoleScopeService();
		Integer limit = context.getLimit();
		Integer startIndex = context.getStartIndex();
		List<UserRoleScope> paged;
		long totalCount;
		int page = startIndex == null || startIndex < 0 ? 0 : startIndex;
		if (limit != null && limit >= 0) {
			totalCount = service.countUserRoleScopes(scopeSearch);
			int firstResult = page * limit;
			paged = limit == 0 || firstResult >= totalCount ? Collections.emptyList()
			        : service.getUserRoleScopes(scopeSearch, firstResult, limit);
		} else {
			paged = service.getUserRoleScopes(scopeSearch);
			totalCount = paged.size();
		}
		List<Location> locations = paged.isEmpty() ? Collections.emptyList()
		        : Context.getLocationService().getAllLocations(true);
		List<UserRoleScopeDTO> data = paged.stream().map(scope -> toDTO(scope, locations)).collect(Collectors.toList());
		Result<UserRoleScopeDTO> result = new Result<>(data, totalCount);
		if (limit != null && limit >= 0) {
			result.setPageIndex(page);
			result.setPageSize(limit);
		}
		return toAlreadyPaged(result, context);
	}
	
	@Override
	protected PageableResult doGetAll(RequestContext context) throws ResponseException {
		return doSearch(context);
	}
	
	@Override
	public UserRoleScopeDTO newDelegate() {
		return new UserRoleScopeDTO();
	}
	
	@Override
	public UserRoleScopeDTO save(UserRoleScopeDTO delegate) {
		// webservices.rest 3.2+ removed the ValidateUtil.validate call from
		// DelegatingCrudResource.create, so the @Handler validator no longer runs on REST saves;
		// run it explicitly so a scope without locations or operation types is a 400 instead of
		// a 201 that grants nothing
		validateDelegate(new UserRoleScopeDTOValidator(), delegate, "userRoleScopeDTO");
		UserRoleScopeService service = getUserRoleScopeService();
		UserRoleScope userRoleScope;
		if (StringUtils.isNotBlank(delegate.getUuid())) {
			userRoleScope = service.getUserRoleScopeByUuid(delegate.getUuid());
			if (userRoleScope == null) {
				throw new APIException("User role scope " + delegate.getUuid() + " not found");
			}
			if (userRoleScope.getUser().getUuid().equalsIgnoreCase(Context.getAuthenticatedUser().getUuid())) {
				throw new StockManagementException(
				        Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.useruuid.selfupdate"));
			}
		} else {
			userRoleScope = new UserRoleScope();
			User user = Context.getUserService().getUserByUuid(delegate.getUserUuid());
			if (user == null) {
				throw new StockManagementException(
				        Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.user.notfound"));
			}
			userRoleScope.setUser(user);
			if (userRoleScope.getUser().getUuid().equalsIgnoreCase(Context.getAuthenticatedUser().getUuid())) {
				throw new StockManagementException(
				        Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.useruuid.selfupdate"));
			}
		}
		
		Role role = Context.getUserService().getRole(delegate.getRole());
		if (role == null) {
			throw new StockManagementException(
			        Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.role.notfound"));
		}
		
		userRoleScope.setRole(role);
		// UserRoleScope.setPermanent/setEnabled unbox to primitives and NPE on null; a scope saved
		// without either defaults to false instead of failing when unboxed
		userRoleScope.setPermanent(Boolean.TRUE.equals(delegate.getPermanent()));
		userRoleScope.setActiveFrom(delegate.getActiveFrom());
		userRoleScope.setActiveTo(delegate.getActiveTo());
		userRoleScope.setEnabled(Boolean.TRUE.equals(delegate.getEnabled()));
		
		reconcileLocations(userRoleScope, delegate.getLocations());
		reconcileOperationTypes(userRoleScope, delegate.getOperationTypes());
		
		UserRoleScope saved = service.saveUserRoleScope(userRoleScope);
		return getByUniqueId(saved.getUuid());
	}
	
	private void reconcileLocations(UserRoleScope userRoleScope, List<UserRoleScopeLocationDTO> locationDtos) {
		if (userRoleScope.getUserRoleScopeLocations() == null) {
			userRoleScope.setUserRoleScopeLocations(new LinkedHashSet<>());
		}
		LocationService locationService = Context.getLocationService();
		List<UserRoleScopeLocationDTO> requested = locationDtos == null ? Collections.emptyList() : locationDtos;
		for (UserRoleScopeLocationDTO locationDto : requested) {
			Location location = locationService.getLocationByUuid(locationDto.getLocationUuid());
			if (location == null) {
				throw new StockManagementException(String.format(
				    Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.location.invalid"),
				    locationDto.getUuid()));
			}
			Optional<UserRoleScopeLocation> existing = userRoleScope.getUserRoleScopeLocations().stream()
			        .filter(p -> !Boolean.TRUE.equals(p.getVoided()) && p.getLocation() != null
			                && p.getLocation().getUuid().equalsIgnoreCase(locationDto.getLocationUuid()))
			        .findAny();
			if (existing.isPresent()) {
				boolean enableDescendants = Boolean.TRUE.equals(locationDto.getEnableDescendants());
				if (existing.get().getEnableDescendants() != enableDescendants) {
					existing.get().setEnableDescendants(enableDescendants);
				}
			} else {
				UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
				scopeLocation.setUserRoleScope(userRoleScope);
				scopeLocation.setLocation(location);
				scopeLocation.setEnableDescendants(Boolean.TRUE.equals(locationDto.getEnableDescendants()));
				userRoleScope.getUserRoleScopeLocations().add(scopeLocation);
			}
		}
		if (locationDtos != null) {
			User voidedBy = Context.getAuthenticatedUser();
			Date now = new Date();
			for (UserRoleScopeLocation existing : userRoleScope.getUserRoleScopeLocations()) {
				if (!Boolean.TRUE.equals(existing.getVoided()) && existing.getLocation() != null && locationDtos.stream()
				        .noneMatch(x -> x.getLocationUuid().equalsIgnoreCase(existing.getLocation().getUuid()))) {
					existing.setVoided(true);
					existing.setVoidedBy(voidedBy);
					existing.setDateVoided(now);
				}
			}
		}
	}
	
	private void reconcileOperationTypes(UserRoleScope userRoleScope,
	        List<UserRoleScopeOperationTypeDTO> operationTypeDtos) {
		if (userRoleScope.getUserRoleScopeOperationTypes() == null) {
			userRoleScope.setUserRoleScopeOperationTypes(new LinkedHashSet<>());
		}
		List<UserRoleScopeOperationTypeDTO> requested = operationTypeDtos == null ? Collections.emptyList()
		        : operationTypeDtos;
		for (UserRoleScopeOperationTypeDTO opDto : requested) {
			StockOperationType stockOperationType = StockOperationType.fromOperationType(opDto.getOperationType());
			if (stockOperationType == null) {
				throw new StockManagementException(String.format(
				    Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.operationtype.invalid"),
				    opDto.getOperationType()));
			}
			Optional<UserRoleScopeOperationType> existing = userRoleScope.getUserRoleScopeOperationTypes().stream()
			        .filter(p -> !Boolean.TRUE.equals(p.getVoided()) && p.getStockOperationType() == stockOperationType)
			        .findAny();
			if (!existing.isPresent()) {
				UserRoleScopeOperationType scopeOpType = new UserRoleScopeOperationType();
				scopeOpType.setUserRoleScope(userRoleScope);
				scopeOpType.setStockOperationType(stockOperationType);
				userRoleScope.getUserRoleScopeOperationTypes().add(scopeOpType);
			}
		}
		if (operationTypeDtos != null) {
			User voidedBy = Context.getAuthenticatedUser();
			Date now = new Date();
			for (UserRoleScopeOperationType existing : userRoleScope.getUserRoleScopeOperationTypes()) {
				if (!Boolean.TRUE.equals(existing.getVoided()) && existing.getStockOperationType() != null
				        && operationTypeDtos.stream().noneMatch(
				            x -> existing.getStockOperationType().getOperationType().equals(x.getOperationType()))) {
					existing.setVoided(true);
					existing.setVoidedBy(voidedBy);
					existing.setDateVoided(now);
				}
			}
		}
	}
	
	private UserRoleScopeDTO toDTO(UserRoleScope userRoleScope, List<Location> locations) {
		UserRoleScopeDTO dto = new UserRoleScopeDTO();
		dto.setId(userRoleScope.getId());
		dto.setUuid(userRoleScope.getUuid());
		dto.setActiveFrom(userRoleScope.getActiveFrom());
		dto.setActiveTo(userRoleScope.getActiveTo());
		dto.setEnabled(userRoleScope.getEnabled());
		dto.setPermanent(userRoleScope.getPermanent());
		dto.setUserUuid(userRoleScope.getUser().getUuid());
		dto.setRole(userRoleScope.getRole().getRole());
		dto.setUserName(userRoleScope.getUser().getUsername());
		dto.setUserFamilyName(userRoleScope.getUser().getFamilyName());
		dto.setUserGivenName(userRoleScope.getUser().getGivenName());
		dto.setLocations(mapToLocationDTOs(userRoleScope, locations));
		dto.setOperationTypes(mapToOperationTypeDTOs(userRoleScope));
		return dto;
	}
	
	private List<UserRoleScopeLocationDTO> mapToLocationDTOs(UserRoleScope userRoleScope, List<Location> locations) {
		List<UserRoleScopeLocationDTO> result = new ArrayList<>();
		if (userRoleScope.getUserRoleScopeLocations() == null) {
			return result;
		}
		for (UserRoleScopeLocation scopeLocation : userRoleScope.getUserRoleScopeLocations()) {
			if (Boolean.TRUE.equals(scopeLocation.getVoided()) || scopeLocation.getLocation() == null) {
				continue;
			}
			Optional<Location> location = locations.stream()
			        .filter(p -> p.getId().equals(scopeLocation.getLocation().getId())).findFirst();
			if (!location.isPresent()) {
				continue;
			}
			UserRoleScopeLocationDTO locationDto = new UserRoleScopeLocationDTO();
			locationDto.setUuid(scopeLocation.getUuid());
			locationDto.setEnableDescendants(scopeLocation.getEnableDescendants());
			locationDto.setLocationName(location.get().getName());
			locationDto.setLocationUuid(location.get().getUuid());
			locationDto.setUserRoleScopeId(userRoleScope.getId());
			result.add(locationDto);
		}
		return result;
	}
	
	private List<UserRoleScopeOperationTypeDTO> mapToOperationTypeDTOs(UserRoleScope userRoleScope) {
		List<UserRoleScopeOperationTypeDTO> result = new ArrayList<>();
		if (userRoleScope.getUserRoleScopeOperationTypes() == null) {
			return result;
		}
		for (UserRoleScopeOperationType scopeOpType : userRoleScope.getUserRoleScopeOperationTypes()) {
			if (Boolean.TRUE.equals(scopeOpType.getVoided()) || scopeOpType.getStockOperationType() == null) {
				continue;
			}
			StockOperationType stockOperationType = scopeOpType.getStockOperationType();
			UserRoleScopeOperationTypeDTO opDto = new UserRoleScopeOperationTypeDTO();
			opDto.setUuid(scopeOpType.getUuid());
			opDto.setOperationTypeName(stockOperationType.getName());
			opDto.setOperationType(stockOperationType.getOperationType());
			opDto.setUserRoleScopeId(userRoleScope.getId());
			result.add(opDto);
		}
		return result;
	}
	
	@Override
	public void purge(UserRoleScopeDTO delegate, RequestContext context) throws ResponseException {
		delete(delegate, null, context);
	}
	
	@Override
	public DelegatingResourceDescription getCreatableProperties() throws ResourceDoesNotSupportOperationException {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("userUuid");
		description.addProperty("role");
		description.addProperty("permanent");
		description.addProperty("activeFrom");
		description.addProperty("activeTo");
		description.addProperty("enabled");
		description.addProperty("locations");
		description.addProperty("operationTypes");
		return description;
	}
	
	@Override
	public DelegatingResourceDescription getUpdatableProperties() {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("role");
		description.addProperty("permanent");
		description.addProperty("activeFrom");
		description.addProperty("activeTo");
		description.addProperty("enabled");
		description.addProperty("locations");
		description.addProperty("operationTypes");
		return description;
	}
	
	@Override
	public DelegatingResourceDescription getRepresentationDescription(Representation rep) {
		DelegatingResourceDescription description = new DelegatingResourceDescription();
		description.addProperty("uuid");
		description.addProperty("userUuid");
		description.addProperty("userName");
		description.addProperty("userGivenName");
		description.addProperty("userFamilyName");
		description.addProperty("role");
		description.addProperty("permanent");
		description.addProperty("activeFrom");
		description.addProperty("activeTo");
		description.addProperty("enabled");
		description.addProperty("locations", Representation.FULL);
		description.addProperty("operationTypes", Representation.FULL);
		
		if (rep instanceof DefaultRepresentation) {
			description.addLink("full", ".?v=" + RestConstants.REPRESENTATION_FULL);
		}
		
		if (rep instanceof FullRepresentation) {
			description.addSelfLink();
		}
		
		if (rep instanceof RefRepresentation) {
			description.addProperty("uuid");
		}
		return description;
	}
	
	@PropertyGetter("locations")
	public Collection<SimpleObject> getLocations(UserRoleScopeDTO userRoleScope) {
		if (userRoleScope.getLocations() == null || userRoleScope.getLocations().size() == 0) {
			return new ArrayList<SimpleObject>();
		}
		
		return userRoleScope.getLocations().stream()
		        .map(
		            p -> new SimpleObject().add("locationUuid", p.getLocationUuid()).add("locationName", p.getLocationName())
		                    .add("enableDescendants", p.getEnableDescendants()).add("uuid", p.getUuid()))
		        .collect(Collectors.toList());
		
	}
	
	@PropertyGetter("operationTypes")
	public Collection<SimpleObject> getOperationTypes(UserRoleScopeDTO userRoleScope) {
		if (userRoleScope.getOperationTypes() == null || userRoleScope.getOperationTypes().size() == 0) {
			return new ArrayList<SimpleObject>();
		}
		
		return userRoleScope
		        .getOperationTypes().stream().map(p -> new SimpleObject().add("uuid", p.getUuid())
		                .add("operationTypeName", p.getOperationTypeName()).add("operationType", p.getOperationType()))
		        .collect(Collectors.toList());
	}
	
	@Override
	public Model getGETModel(Representation rep) {
		ModelImpl modelImpl = (ModelImpl) super.getGETModel(rep);
		if (rep instanceof DefaultRepresentation || rep instanceof FullRepresentation) {
			modelImpl.property("uuid", new StringProperty()).property("permanent", new BooleanProperty())
			        .property("activeFrom", new DateTimeProperty()).property("activeTo", new DateTimeProperty())
			        .property("enabled", new BooleanProperty()).property("locations", new ArrayProperty())
			        .property("operationTypes", new ArrayProperty());
		}
		if (rep instanceof DefaultRepresentation) {
			
		}
		
		if (rep instanceof FullRepresentation) {
			
		}
		
		if (rep instanceof RefRepresentation) {
			modelImpl.property("uuid", new StringProperty());
		}
		
		return modelImpl;
	}
}
