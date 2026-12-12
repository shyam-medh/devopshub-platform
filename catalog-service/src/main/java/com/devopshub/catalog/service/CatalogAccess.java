package com.devopshub.catalog.service;

import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.CurrentUser;

/** Ownership rules: ADMIN, or a MAINTAINER of the owning team, may change an asset. */
final class CatalogAccess {

    private CatalogAccess() {
    }

    static boolean canManage(AuthenticatedUser user, Long ownerTeamId) {
        return user.isAdmin() || (ownerTeamId != null && user.isMaintainerOf(ownerTeamId));
    }

    static AuthenticatedUser requireManage(Long ownerTeamId) {
        AuthenticatedUser user = CurrentUser.require();
        if (!canManage(user, ownerTeamId)) {
            throw DevOpsHubException.forbidden(ownerTeamId == null
                    ? "Only an ADMIN can change an asset that has no owning team"
                    : "Only an ADMIN or a maintainer of the owning team can change this asset");
        }
        return user;
    }
}
