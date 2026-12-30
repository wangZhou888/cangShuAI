import { useUserStore } from '@/store/modules/user'

export default function auth() {
  return {
    /** 验证用户是否具备某权限 */
    hasPermi(permission) {
      return hasPermissions(permission)
    },
    /** 验证用户是否不具备某权限 */
    lacksPermi(permission) {
      return !hasPermissions(permission)
    },
    /**
     * 验证用户是否具有以下任意一个权限
     */
    hasPermiOr(permissions) {
      return permissions.some(item => hasPermissions(item))
    },
    /**
     * 验证用户是否具有以下全部权限
     */
    hasPermiAnd(permissions) {
      return permissions.every(item => hasPermissions(item))
    },
    /** 验证用户是否拥有某个角色 */
    hasRole(role) {
      return hasRoles(role)
    },
    /** 验证用户是否不具备某角色 */
    lacksRole(role) {
      return !hasRoles(role)
    },
    /** 验证用户是否具有以下任意一个角色 */
    hasRoleOr(roles) {
      return roles.some(item => hasRoles(item))
    },
    /** 验证用户是否具有以下全部角色 */
    hasRoleAnd(roles) {
      return roles.every(item => hasRoles(item))
    }
  }
}

function hasPermissions(permission) {
  if (permission && permission.length > 0) {
    return useUserStore().permissions.some(v => v === permission)
  }
  return false
}

function hasRoles(role) {
  if (role && role.length > 0) {
    return useUserStore().roles.some(v => v === role)
  }
  return false
}