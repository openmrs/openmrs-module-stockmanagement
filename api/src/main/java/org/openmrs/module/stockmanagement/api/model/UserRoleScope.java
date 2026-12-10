/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.model;

import org.openmrs.Location;
import org.openmrs.Role;
import org.openmrs.User;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import java.io.Serializable;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The persistent class for the stockmgmt_user_role_scope database table.
 */
@Entity
@Table(name = "stockmgmt_user_role_scope")
public class UserRoleScope extends org.openmrs.BaseChangeableOpenmrsData implements Serializable {
	
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "user_role_scope_id")
	private Integer id;
	
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private User user;
	
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "role")
	private Role role;
	
	@Column(name = "is_permanent")
	private boolean permanent;
	
	@Column(name = "active_from")
	private Date activeFrom;
	
	@Column(name = "active_to")
	private Date activeTo;
	
	@Column(name = "enabled")
	private boolean enabled;
	
	@OneToMany(mappedBy = "userRoleScope", cascade = CascadeType.ALL)
	private Set<UserRoleScopeLocation> userRoleScopeLocations;
	
	@OneToMany(mappedBy = "userRoleScope", cascade = CascadeType.ALL)
	private Set<UserRoleScopeOperationType> userRoleScopeOperationTypes;
	
	public UserRoleScope() {
		permanent = true;
	}
	
	public Integer getId() {
		return this.id;
	}
	
	public void setId(Integer id) {
		this.id = id;
	}
	
	public User getUser() {
		return user;
	}
	
	public void setUser(User user) {
		this.user = user;
	}
	
	public Role getRole() {
		return role;
	}
	
	public void setRole(Role role) {
		this.role = role;
	}
	
	public boolean getPermanent() {
		return permanent;
	}
	
	public void setPermanent(Boolean permanent) {
		this.permanent = Boolean.TRUE.equals(permanent);
	}
	
	public Date getActiveFrom() {
		return activeFrom;
	}
	
	public void setActiveFrom(Date activeFrom) {
		this.activeFrom = activeFrom;
	}
	
	public Date getActiveTo() {
		return activeTo;
	}
	
	public void setActiveTo(Date activeTo) {
		this.activeTo = activeTo;
	}
	
	public boolean getEnabled() {
		return enabled;
	}
	
	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}
	
	public Set<UserRoleScopeLocation> getUserRoleScopeLocations() {
		return this.userRoleScopeLocations;
	}
	
	public void setUserRoleScopeLocations(Set<UserRoleScopeLocation> userRoleScopeLocations) {
		this.userRoleScopeLocations = userRoleScopeLocations;
	}
	
	public UserRoleScopeLocation addUserRoleScopeLocation(UserRoleScopeLocation userRoleScopeLocation) {
		if (this.userRoleScopeLocations == null) {
			this.userRoleScopeLocations = new LinkedHashSet<>();
		}
		getUserRoleScopeLocations().add(userRoleScopeLocation);
		userRoleScopeLocation.setUserRoleScope(this);
		
		return userRoleScopeLocation;
	}
	
	public UserRoleScopeLocation removeUserRoleScopeLocation(UserRoleScopeLocation userRoleScopeLocation) {
		if (this.userRoleScopeLocations != null) {
			getUserRoleScopeLocations().remove(userRoleScopeLocation);
		}
		userRoleScopeLocation.setUserRoleScope(null);
		
		return userRoleScopeLocation;
	}
	
	public Set<UserRoleScopeOperationType> getUserRoleScopeOperationTypes() {
		return this.userRoleScopeOperationTypes;
	}
	
	public void setUserRoleScopeOperationTypes(Set<UserRoleScopeOperationType> userRoleScopeOperationTypes) {
		this.userRoleScopeOperationTypes = userRoleScopeOperationTypes;
	}
	
	public UserRoleScopeOperationType addUserRoleScopeOperationType(UserRoleScopeOperationType userRoleScopeOperationType) {
		if (this.userRoleScopeOperationTypes == null) {
			this.userRoleScopeOperationTypes = new LinkedHashSet<>();
		}
		getUserRoleScopeOperationTypes().add(userRoleScopeOperationType);
		userRoleScopeOperationType.setUserRoleScope(this);
		
		return userRoleScopeOperationType;
	}
	
	public UserRoleScopeOperationType removeUserRoleScopeOperationType(
	        UserRoleScopeOperationType userRoleScopeOperationType) {
		if (this.userRoleScopeOperationTypes != null) {
			getUserRoleScopeOperationTypes().remove(userRoleScopeOperationType);
		}
		userRoleScopeOperationType.setUserRoleScope(null);
		
		return userRoleScopeOperationType;
	}
}
