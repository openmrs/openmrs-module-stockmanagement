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
import org.openmrs.BaseChangeableOpenmrsData;
import org.openmrs.Location;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.api.db.hibernate.DbSession;
import org.openmrs.api.db.hibernate.DbSessionFactory;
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

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
		return toDto(scope);
	}
	
	@Override
	protected void delete(UserRoleScopeDTO delegate, String reason, RequestContext context) throws ResponseException {
		if (reason != null && reason.length() > 250) {
			throw new IllegalRequestException("Parameter reason can not exceed 250 characters");
		}
		Set<String> uuidsToDelete = new LinkedHashSet<>();
		if (delegate != null && StringUtils.isNotBlank(delegate.getUuid())) {
			uuidsToDelete.add(delegate.getUuid());
		}
		String ids = context.getParameter("ids");
		if (ids != null && StringUtils.isNotEmpty(ids)) {
			for (String id : ids.split(",")) {
				if (id.isEmpty())
					continue;
				if (id.length() > 38) {
					throw new IllegalRequestException("Id not recognized");
				}
				uuidsToDelete.add(id);
			}
		}
		UserRoleScopeService service = getUserRoleScopeService();
		for (String uuid : uuidsToDelete) {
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
		
		UserRoleScopeSearch.UserRoleScopeSearchBuilder searchBuilder = UserRoleScopeSearch.builder().query(q);
		
		if (locationUuid != null) {
			Location location = Context.getLocationService().getLocationByUuid(locationUuid);
			if (location == null)
				return emptyResult(context);
			searchBuilder.location(location);
		}
		
		if (operationType != null) {
			StockOperationType stockOperationType = StockOperationType.fromOperationType(operationType);
			if (stockOperationType == null)
				return emptyResult(context);
			searchBuilder.operationType(stockOperationType);
		}
		
		UserRoleScopeSearch search = searchBuilder.build();
		UserRoleScopeService service = getUserRoleScopeService();
		Integer limit = context.getLimit();
		Integer startIndex = context.getStartIndex();
		List<UserRoleScope> paged;
		long totalCount;
		int page = startIndex == null || startIndex < 0 ? 0 : startIndex;
		if (limit != null && limit >= 0) {
			totalCount = service.getUserRoleScopeCount(search);
			int firstResult = page * limit;
			paged = limit == 0 || firstResult >= totalCount ? Collections.emptyList()
			        : service.getUserRoleScopes(search, firstResult, limit);
		} else {
			paged = service.getUserRoleScopes(search);
			totalCount = paged.size();
		}
		List<UserRoleScopeDTO> data = paged.stream().map(this::toDto).collect(Collectors.toList());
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
		UserRoleScope userRoleScope = toEntity(delegate);
		try {
			UserRoleScope saved = getUserRoleScopeService().saveUserRoleScope(userRoleScope);
			return getByUniqueId(saved.getUuid());
		}
		catch (RuntimeException e) {
			evictIfManaged(userRoleScope);
			throw e;
		}
	}
	
	private UserRoleScope toEntity(UserRoleScopeDTO delegate) {
		UserRoleScope userRoleScope;
		UserRoleScopeService service = getUserRoleScopeService();
		if (StringUtils.isNotBlank(delegate.getUuid())) {
			userRoleScope = service.getUserRoleScopeByUuid(delegate.getUuid());
			if (userRoleScope == null) {
				throw new APIException("User role scope " + delegate.getUuid() + " not found");
			}
		} else {
			userRoleScope = new UserRoleScope();
			User user = Context.getUserService().getUserByUuid(delegate.getUserUuid());
			if (user == null) {
				throw new StockManagementException(
				        Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.user.notfound"));
			}
			userRoleScope.setUser(user);
		}
		
		Role role = Context.getUserService().getRole(delegate.getRole());
		if (role == null) {
			throw new StockManagementException(
			        Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.role.notfound"));
		}
		
		// Resolve all child references before mutating the loaded entity so a rejected update cannot
		// leave partial dirty changes in the active Hibernate session.
		List<Map.Entry<Location, Boolean>> resolvedLocations = resolveLocations(delegate.getLocations());
		List<StockOperationType> resolvedOperationTypes = resolveOperationTypes(delegate.getOperationTypes());
		
		userRoleScope.setRole(role);
		userRoleScope.setPermanent(Boolean.TRUE.equals(delegate.getPermanent()));
		userRoleScope.setActiveFrom(delegate.getActiveFrom());
		userRoleScope.setActiveTo(delegate.getActiveTo());
		userRoleScope.setEnabled(Boolean.TRUE.equals(delegate.getEnabled()));
		
		if (resolvedLocations != null) {
			applyLocations(userRoleScope, resolvedLocations);
		}
		if (resolvedOperationTypes != null) {
			applyOperationTypes(userRoleScope, resolvedOperationTypes);
		}
		return userRoleScope;
	}
	
	private List<Map.Entry<Location, Boolean>> resolveLocations(List<UserRoleScopeLocationDTO> locationDtos) {
		if (locationDtos == null) {
			return null;
		}
		List<Map.Entry<Location, Boolean>> resolved = new ArrayList<>();
		for (UserRoleScopeLocationDTO locationDto : locationDtos) {
			Location location = Context.getLocationService().getLocationByUuid(locationDto.getLocationUuid());
			if (location == null) {
				throw new StockManagementException(String.format(
				    Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.location.invalid"),
				    locationDto.getLocationUuid()));
			}
			resolved.add(new AbstractMap.SimpleEntry<>(location, Boolean.TRUE.equals(locationDto.getEnableDescendants())));
		}
		return resolved;
	}
	
	private List<StockOperationType> resolveOperationTypes(List<UserRoleScopeOperationTypeDTO> operationTypeDtos) {
		if (operationTypeDtos == null) {
			return null;
		}
		List<StockOperationType> resolved = new ArrayList<>();
		for (UserRoleScopeOperationTypeDTO operationTypeDto : operationTypeDtos) {
			StockOperationType stockOperationType = StockOperationType
			        .fromOperationType(operationTypeDto.getOperationType());
			if (stockOperationType == null) {
				throw new StockManagementException(String.format(
				    Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.operationtype.invalid"),
				    operationTypeDto.getOperationType()));
			}
			resolved.add(stockOperationType);
		}
		return resolved;
	}
	
	private void applyLocations(UserRoleScope userRoleScope, List<Map.Entry<Location, Boolean>> resolvedLocations) {
		for (Map.Entry<Location, Boolean> entry : resolvedLocations) {
			Location location = entry.getKey();
			boolean enableDescendants = entry.getValue();
			Optional<UserRoleScopeLocation> existing = userRoleScope.getUserRoleScopeLocations() == null ? Optional.empty()
			        : userRoleScope.getUserRoleScopeLocations().stream().filter(p -> !Boolean.TRUE.equals(p.getVoided())
			                && p.getLocation() != null && p.getLocation().getUuid().equalsIgnoreCase(location.getUuid()))
			                .findAny();
			if (existing.isPresent()) {
				existing.get().setEnableDescendants(enableDescendants);
			} else {
				UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
				scopeLocation.setLocation(location);
				scopeLocation.setEnableDescendants(enableDescendants);
				userRoleScope.addUserRoleScopeLocation(scopeLocation);
			}
		}
		if (userRoleScope.getUserRoleScopeLocations() != null) {
			for (UserRoleScopeLocation existing : userRoleScope.getUserRoleScopeLocations()) {
				if (!Boolean.TRUE.equals(existing.getVoided()) && existing.getLocation() != null
				        && resolvedLocations.stream().noneMatch(
				            entry -> entry.getKey().getUuid().equalsIgnoreCase(existing.getLocation().getUuid()))) {
					existing.setVoided(true);
				}
			}
		}
	}
	
	private void applyOperationTypes(UserRoleScope userRoleScope, List<StockOperationType> requestedTypes) {
		for (StockOperationType stockOperationType : requestedTypes) {
			boolean alreadyPresent = userRoleScope.getUserRoleScopeOperationTypes() != null
			        && userRoleScope.getUserRoleScopeOperationTypes().stream().anyMatch(
			            p -> !Boolean.TRUE.equals(p.getVoided()) && p.getStockOperationType() == stockOperationType);
			if (!alreadyPresent) {
				UserRoleScopeOperationType scopeOperationType = new UserRoleScopeOperationType();
				scopeOperationType.setStockOperationType(stockOperationType);
				userRoleScope.addUserRoleScopeOperationType(scopeOperationType);
			}
		}
		if (userRoleScope.getUserRoleScopeOperationTypes() != null) {
			for (UserRoleScopeOperationType existing : userRoleScope.getUserRoleScopeOperationTypes()) {
				if (!Boolean.TRUE.equals(existing.getVoided()) && existing.getStockOperationType() != null
				        && !requestedTypes.contains(existing.getStockOperationType())) {
					existing.setVoided(true);
				}
			}
		}
	}
	
	private void evictIfManaged(UserRoleScope userRoleScope) {
		if (userRoleScope == null || userRoleScope.getId() == null) {
			return;
		}
		try {
			List<DbSessionFactory> factories = Context.getRegisteredComponents(DbSessionFactory.class);
			if (!factories.isEmpty()) {
				DbSession session = factories.get(0).getCurrentSession();
				if (session.contains(userRoleScope)) {
					session.evict(userRoleScope);
				}
			}
		}
		catch (Exception ignored) {
			// Context or session may not be open in pure unit tests
		}
	}
	
	private UserRoleScopeDTO toDto(UserRoleScope scope) {
		UserRoleScopeDTO dto = new UserRoleScopeDTO();
		dto.setId(scope.getId());
		dto.setUuid(scope.getUuid());
		dto.setActiveFrom(scope.getActiveFrom());
		dto.setActiveTo(scope.getActiveTo());
		dto.setEnabled(scope.getEnabled());
		dto.setPermanent(scope.getPermanent());
		if (scope.getUser() != null) {
			dto.setUserUuid(scope.getUser().getUuid());
			dto.setUserName(scope.getUser().getUsername());
			dto.setUserGivenName(scope.getUser().getGivenName());
			dto.setUserFamilyName(scope.getUser().getFamilyName());
		}
		if (scope.getRole() != null) {
			dto.setRole(scope.getRole().getRole());
		}
		List<UserRoleScopeLocationDTO> locationDtos = new ArrayList<>();
		activeSortedByNewest(scope.getUserRoleScopeLocations()).forEach(scopeLocation -> {
			if (scopeLocation.getLocation() == null) {
				return;
			}
			UserRoleScopeLocationDTO locationDto = new UserRoleScopeLocationDTO();
			locationDto.setUuid(scopeLocation.getUuid());
			locationDto.setEnableDescendants(scopeLocation.getEnableDescendants());
			locationDto.setLocationName(scopeLocation.getLocation().getName());
			locationDto.setLocationUuid(scopeLocation.getLocation().getUuid());
			locationDto.setUserRoleScopeId(scope.getId());
			locationDtos.add(locationDto);
		});
		dto.setLocations(locationDtos);
		
		List<UserRoleScopeOperationTypeDTO> operationTypeDtos = new ArrayList<>();
		activeSortedByNewest(scope.getUserRoleScopeOperationTypes()).forEach(scopeOperationType -> {
			if (scopeOperationType.getStockOperationType() == null) {
				return;
			}
			StockOperationType stockOperationType = scopeOperationType.getStockOperationType();
			UserRoleScopeOperationTypeDTO operationTypeDto = new UserRoleScopeOperationTypeDTO();
			operationTypeDto.setUuid(scopeOperationType.getUuid());
			operationTypeDto.setOperationTypeName(stockOperationType.getName());
			operationTypeDto.setOperationType(stockOperationType.getOperationType());
			operationTypeDto.setUserRoleScopeId(scope.getId());
			operationTypeDtos.add(operationTypeDto);
		});
		dto.setOperationTypes(operationTypeDtos);
		return dto;
	}
	
	private static <T extends BaseChangeableOpenmrsData> Stream<T> activeSortedByNewest(Collection<T> items) {
		if (items == null) {
			return Stream.empty();
		}
		return items.stream().filter(item -> !Boolean.TRUE.equals(item.getVoided())).sorted(
		    Comparator.comparing(BaseChangeableOpenmrsData::getDateCreated, Comparator.nullsLast(Comparator.reverseOrder()))
		            .thenComparing(BaseChangeableOpenmrsData::getId, Comparator.nullsLast(Comparator.naturalOrder())));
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
