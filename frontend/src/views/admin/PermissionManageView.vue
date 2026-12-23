<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { rbacApi } from '@/api/rbacApi';
import { useAuthStore } from '@/stores/auth';
import type {
  AdminUserCreatePayload,
  AdminUserSummary,
  AdminUserUpdatePayload,
  PermissionItem,
  RoleItem,
  RoleUpsertPayload,
} from '@/types/rbac';

const authStore = useAuthStore();
const canManageRoles = computed(() => authStore.hasPermission('ROLE_MANAGE'));
const canManageUsers = computed(() => authStore.hasPermission('USER_MANAGE'));

const activeTab = ref<'roles' | 'users'>(canManageRoles.value ? 'roles' : 'users');

const permissions = ref<PermissionItem[]>([]);
const roles = ref<RoleItem[]>([]);
const users = ref<AdminUserSummary[]>([]);

const loading = ref(true);
const errorMessage = ref('');
const successMessage = ref('');

// 角色權限矩陣暫存狀態 (roleId -> permissionCode[])
const draftPermissions = ref<Record<number, string[]>>({});
const dirtyRoleIds = ref<number[]>([]);
const savingRoleId = ref<number | null>(null);

// 新增 / 編輯角色 Modal
const roleModalOpen = ref(false);
const editingRoleId = ref<number | null>(null);
const savingRoleModal = ref(false);
const roleFormError = ref('');
const roleForm = ref<RoleUpsertPayload>({
  code: '',
  name: '',
  description: '',
  permissionCodes: [],
});

// 新增 / 編輯員工 Modal
const userModalOpen = ref(false);
const editingUser = ref<AdminUserSummary | null>(null);
const savingUserModal = ref(false);
const userFormError = ref('');
const togglingUserId = ref<number | null>(null);
const userForm = ref<{
  username: string;
  password: string;
  displayName: string;
  role: string;
  active: boolean;
}>({
  username: '',
  password: '',
  displayName: '',
  role: 'KITCHEN',
  active: true,
});

const MODULE_LABELS: Record<string, string> = {
  KITCHEN: '廚房與訂單管理',
  MENU: '菜單與規格管理',
  TABLE: '餐桌與 QR 碼管理',
  SECURITY: '角色權限與帳號安全',
};

const PROTECTED_ADMIN_CODES = ['ROLE_MANAGE', 'USER_MANAGE'];

const groupedPermissions = computed(() => {
  const groups: { module: string; label: string; items: PermissionItem[] }[] = [];
  for (const perm of permissions.value) {
    let bucket = groups.find((g) => g.module === perm.module);
    if (!bucket) {
      bucket = {
        module: perm.module,
        label: MODULE_LABELS[perm.module] || perm.module,
        items: [],
      };
      groups.push(bucket);
    }
    bucket.items.push(perm);
  }
  return groups;
});

function showSuccess(msg: string) {
  successMessage.value = msg;
  window.setTimeout(() => {
    if (successMessage.value === msg) {
      successMessage.value = '';
    }
  }, 3000);
}

function syncDraftsFromRoles() {
  const map: Record<number, string[]> = {};
  for (const role of roles.value) {
    map[role.id] = [...role.permissionCodes];
  }
  draftPermissions.value = map;
  dirtyRoleIds.value = [];
}

async function loadAllData() {
  loading.value = true;
  errorMessage.value = '';
  try {
    const [permList, roleList] = await Promise.all([
      rbacApi.listPermissions(),
      rbacApi.listRoles(),
    ]);
    permissions.value = permList;
    roles.value = roleList;
    syncDraftsFromRoles();

    if (canManageUsers.value) {
      users.value = await rbacApi.listUsers();
    }
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '載入權限與角色資料失敗';
  } finally {
    loading.value = false;
  }
}

function hasDraftPermission(roleId: number, permCode: string): boolean {
  return (draftPermissions.value[roleId] || []).includes(permCode);
}

function isPermissionLocked(role: RoleItem, permCode: string): boolean {
  return role.system && PROTECTED_ADMIN_CODES.includes(permCode);
}

function toggleMatrixPermission(role: RoleItem, permCode: string) {
  if (!canManageRoles.value || isPermissionLocked(role, permCode)) return;
  const current = draftPermissions.value[role.id] || [];
  const next = current.includes(permCode)
    ? current.filter((c) => c !== permCode)
    : [...current, permCode];

  draftPermissions.value = {
    ...draftPermissions.value,
    [role.id]: next,
  };

  const originalSorted = [...role.permissionCodes].sort().join(',');
  const nextSorted = [...next].sort().join(',');
  if (originalSorted !== nextSorted) {
    if (!dirtyRoleIds.value.includes(role.id)) {
      dirtyRoleIds.value = [...dirtyRoleIds.value, role.id];
    }
  } else {
    dirtyRoleIds.value = dirtyRoleIds.value.filter((id) => id !== role.id);
  }
}

async function saveRoleMatrix(role: RoleItem) {
  savingRoleId.value = role.id;
  errorMessage.value = '';
  try {
    const codes = draftPermissions.value[role.id] || [];
    const updated = await rbacApi.updateRolePermissions(role.id, codes);
    roles.value = roles.value.map((r) => (r.id === updated.id ? updated : r));
    draftPermissions.value = {
      ...draftPermissions.value,
      [updated.id]: [...updated.permissionCodes],
    };
    dirtyRoleIds.value = dirtyRoleIds.value.filter((id) => id !== updated.id);
    if (authStore.user?.role === updated.code) {
      await authStore.verifySession();
    }
    showSuccess(`已儲存角色「${updated.name}」的權限設定（即時生效）`);
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '儲存角色權限失敗';
  } finally {
    savingRoleId.value = null;
  }
}

function openCreateRoleModal() {
  editingRoleId.value = null;
  roleFormError.value = '';
  roleForm.value = {
    code: '',
    name: '',
    description: '',
    permissionCodes: ['KITCHEN_VIEW'],
  };
  roleModalOpen.value = true;
}

function openEditRoleModal(role: RoleItem) {
  editingRoleId.value = role.id;
  roleFormError.value = '';
  roleForm.value = {
    code: role.code,
    name: role.name,
    description: role.description || '',
    permissionCodes: [...(draftPermissions.value[role.id] || role.permissionCodes)],
  };
  roleModalOpen.value = true;
}

function toggleModalRolePermission(permCode: string) {
  const exists = roleForm.value.permissionCodes.includes(permCode);
  roleForm.value.permissionCodes = exists
    ? roleForm.value.permissionCodes.filter((c) => c !== permCode)
    : [...roleForm.value.permissionCodes, permCode];
}

async function submitRoleModal() {
  if (!roleForm.value.code.trim() || !roleForm.value.name.trim()) {
    roleFormError.value = '請填寫角色代碼與名稱';
    return;
  }
  savingRoleModal.value = true;
  roleFormError.value = '';
  try {
    const payload: RoleUpsertPayload = {
      code: roleForm.value.code.trim().toUpperCase(),
      name: roleForm.value.name.trim(),
      description: roleForm.value.description.trim(),
      permissionCodes: roleForm.value.permissionCodes,
    };
    if (editingRoleId.value === null) {
      const created = await rbacApi.createRole(payload);
      roles.value = [...roles.value, created];
      draftPermissions.value = {
        ...draftPermissions.value,
        [created.id]: [...created.permissionCodes],
      };
      showSuccess(`已建立新角色「${created.name}」`);
    } else {
      const updated = await rbacApi.updateRole(editingRoleId.value, payload);
      roles.value = roles.value.map((r) => (r.id === updated.id ? updated : r));
      draftPermissions.value = {
        ...draftPermissions.value,
        [updated.id]: [...updated.permissionCodes],
      };
      dirtyRoleIds.value = dirtyRoleIds.value.filter((id) => id !== updated.id);
      if (authStore.user?.role === updated.code) {
        await authStore.verifySession();
      }
      showSuccess(`已更新角色「${updated.name}」`);
    }
    roleModalOpen.value = false;
  } catch (err) {
    roleFormError.value = err instanceof Error ? err.message : '儲存角色失敗';
  } finally {
    savingRoleModal.value = false;
  }
}

async function deleteRole(role: RoleItem) {
  const confirmed = window.confirm(`確定要刪除角色「${role.name} (${role.code})」嗎？`);
  if (!confirmed) return;
  errorMessage.value = '';
  try {
    await rbacApi.deleteRole(role.id);
    roles.value = roles.value.filter((r) => r.id !== role.id);
    dirtyRoleIds.value = dirtyRoleIds.value.filter((id) => id !== role.id);
    showSuccess(`已刪除角色「${role.name}」`);
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '刪除角色失敗';
  }
}

function openCreateUserModal() {
  editingUser.value = null;
  userFormError.value = '';
  userForm.value = {
    username: '',
    password: '',
    displayName: '',
    role: roles.value.find((r) => r.code === 'KITCHEN')?.code || roles.value[0]?.code || 'ADMIN',
    active: true,
  };
  userModalOpen.value = true;
}

function openEditUserModal(user: AdminUserSummary) {
  editingUser.value = user;
  userFormError.value = '';
  userForm.value = {
    username: user.username,
    password: '',
    displayName: user.displayName,
    role: user.role,
    active: user.active,
  };
  userModalOpen.value = true;
}

async function submitUserModal() {
  if (!userForm.value.displayName.trim()) {
    userFormError.value = '請填寫顯示名稱';
    return;
  }
  savingUserModal.value = true;
  userFormError.value = '';
  try {
    if (editingUser.value === null) {
      if (!userForm.value.username.trim() || userForm.value.password.length < 6) {
        userFormError.value = '請填寫帳號與至少 6 碼的初始密碼';
        savingUserModal.value = false;
        return;
      }
      const payload: AdminUserCreatePayload = {
        username: userForm.value.username.trim(),
        password: userForm.value.password,
        displayName: userForm.value.displayName.trim(),
        role: userForm.value.role,
        active: userForm.value.active,
      };
      const created = await rbacApi.createUser(payload);
      users.value = [...users.value, created];
      showSuccess(`已建立員工帳號「${created.username}」`);
    } else {
      const payload: AdminUserUpdatePayload = {
        displayName: userForm.value.displayName.trim(),
        role: userForm.value.role,
        active: userForm.value.active,
        newPassword: userForm.value.password.trim() ? userForm.value.password.trim() : undefined,
      };
      const updated = await rbacApi.updateUser(editingUser.value.id, payload);
      users.value = users.value.map((u) => (u.id === updated.id ? updated : u));
      if (authStore.user?.username === updated.username) {
        await authStore.verifySession();
      }
      showSuccess(`已更新員工帳號「${updated.username}」`);
    }
    userModalOpen.value = false;
  } catch (err) {
    userFormError.value = err instanceof Error ? err.message : '儲存員工帳號失敗';
  } finally {
    savingUserModal.value = false;
  }
}

async function toggleUserActive(user: AdminUserSummary) {
  togglingUserId.value = user.id;
  errorMessage.value = '';
  try {
    const updated = await rbacApi.toggleUserStatus(user.id, !user.active);
    users.value = users.value.map((u) => (u.id === updated.id ? updated : u));
    showSuccess(`已${updated.active ? '啟用' : '停用'}帳號「${updated.username}」`);
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '切換帳號狀態失敗';
  } finally {
    togglingUserId.value = null;
  }
}

async function deleteUser(user: AdminUserSummary) {
  const confirmed = window.confirm(`確定要刪除員工帳號「${user.displayName} (@${user.username})」嗎？`);
  if (!confirmed) return;
  errorMessage.value = '';
  try {
    await rbacApi.deleteUser(user.id);
    users.value = users.value.filter((u) => u.id !== user.id);
    showSuccess(`已刪除帳號「${user.username}」`);
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : '刪除員工帳號失敗';
  }
}

onMounted(loadAllData);
</script>

<template>
  <div class="rbac-page">
    <header class="rbac-page__header">
      <div>
        <h1 class="rbac-page__title">權限與帳號設定</h1>
        <p class="rbac-page__subtitle">透過 RBAC 角色權限矩陣管理各職務可操作的後台功能，變更後立即生效</p>
      </div>
      <div class="rbac-page__header-actions">
        <button
          v-if="activeTab === 'roles' && canManageRoles"
          type="button"
          class="rbac-page__primary-btn"
          @click="openCreateRoleModal"
        >
          + 新增自訂角色
        </button>
        <button
          v-if="activeTab === 'users' && canManageUsers"
          type="button"
          class="rbac-page__primary-btn"
          @click="openCreateUserModal"
        >
          + 新增員工帳號
        </button>
      </div>
    </header>

    <div class="rbac-page__tabs">
      <button
        v-if="canManageRoles"
        type="button"
        class="rbac-page__tab"
        :class="{ 'rbac-page__tab--active': activeTab === 'roles' }"
        @click="activeTab = 'roles'"
      >
        角色權限矩陣 ({{ roles.length }})
      </button>
      <button
        v-if="canManageUsers"
        type="button"
        class="rbac-page__tab"
        :class="{ 'rbac-page__tab--active': activeTab === 'users' }"
        @click="activeTab = 'users'"
      >
        後台員工帳號 ({{ users.length }})
      </button>
    </div>

    <p v-if="errorMessage" class="rbac-page__alert rbac-page__alert--error">{{ errorMessage }}</p>
    <p v-if="successMessage" class="rbac-page__alert rbac-page__alert--success">{{ successMessage }}</p>

    <div v-if="loading" class="rbac-page__loading">正在載入角色與權限設定...</div>

    <!-- Tab 1: 角色權限矩陣 -->
    <section v-else-if="activeTab === 'roles' && canManageRoles" class="matrix-section">
      <div class="matrix-card">
        <table class="matrix-table">
          <thead>
            <tr>
              <th class="matrix-table__perm-col">功能模組與細粒度權限</th>
              <th v-for="role in roles" :key="role.id" class="matrix-table__role-col">
                <div class="role-head">
                  <div class="role-head__title-row">
                    <strong>{{ role.name }}</strong>
                    <span v-if="role.system" class="role-head__sys-badge">系統內建</span>
                  </div>
                  <code class="role-head__code">{{ role.code }}</code>
                  <p v-if="role.description" class="role-head__desc">{{ role.description }}</p>
                  <div class="role-head__actions">
                    <button
                      type="button"
                      class="role-head__mini-btn"
                      @click="openEditRoleModal(role)"
                    >
                      編輯
                    </button>
                    <button
                      v-if="!role.system"
                      type="button"
                      class="role-head__mini-btn role-head__mini-btn--danger"
                      @click="deleteRole(role)"
                    >
                      刪除
                    </button>
                  </div>
                </div>
              </th>
            </tr>
          </thead>

          <tbody>
            <template v-for="group in groupedPermissions" :key="group.module">
              <tr class="matrix-table__group-row">
                <td :colspan="roles.length + 1">{{ group.label }}</td>
              </tr>
              <tr v-for="perm in group.items" :key="perm.id" class="matrix-table__perm-row">
                <td>
                  <div class="perm-cell">
                    <strong class="perm-cell__name">{{ perm.name }}</strong>
                    <code class="perm-cell__code">{{ perm.code }}</code>
                    <p v-if="perm.description" class="perm-cell__desc">{{ perm.description }}</p>
                  </div>
                </td>
                <td v-for="role in roles" :key="`${role.id}-${perm.code}`" class="matrix-table__check-cell">
                  <label
                    class="matrix-check"
                    :class="{
                      'matrix-check--checked': hasDraftPermission(role.id, perm.code),
                      'matrix-check--locked': isPermissionLocked(role, perm.code),
                    }"
                  >
                    <input
                      type="checkbox"
                      :checked="hasDraftPermission(role.id, perm.code)"
                      :disabled="isPermissionLocked(role, perm.code)"
                      @change="toggleMatrixPermission(role, perm.code)"
                    />
                    <span>{{ hasDraftPermission(role.id, perm.code) ? '允許' : '禁止' }}</span>
                  </label>
                </td>
              </tr>
            </template>
          </tbody>

          <tfoot>
            <tr>
              <td class="matrix-table__foot-label">變更後點擊對應角色儲存，後端即時套用新權限</td>
              <td v-for="role in roles" :key="`save-${role.id}`" class="matrix-table__save-cell">
                <button
                  type="button"
                  class="matrix-table__save-btn"
                  :class="{ 'matrix-table__save-btn--dirty': dirtyRoleIds.includes(role.id) }"
                  :disabled="!dirtyRoleIds.includes(role.id) || savingRoleId === role.id"
                  @click="saveRoleMatrix(role)"
                >
                  {{
                    savingRoleId === role.id
                      ? '儲存中...'
                      : dirtyRoleIds.includes(role.id)
                        ? '儲存權限變更'
                        : '已同步'
                  }}
                </button>
              </td>
            </tr>
          </tfoot>
        </table>
      </div>
    </section>

    <!-- Tab 2: 後台員工帳號管理 -->
    <section v-else-if="activeTab === 'users' && canManageUsers" class="users-section">
      <div class="users-card">
        <table class="users-table">
          <thead>
            <tr>
              <th>員工姓名與帳號</th>
              <th>指派角色</th>
              <th>帳號狀態</th>
              <th>最後更新</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="u in users" :key="u.id">
              <td>
                <div class="user-cell">
                  <strong>
                    {{ u.displayName }}
                    <span v-if="authStore.user?.username === u.username" class="user-cell__self">目前登入</span>
                  </strong>
                  <code class="user-cell__username">@{{ u.username }}</code>
                </div>
              </td>
              <td>
                <span class="user-cell__role-chip">{{ u.roleName }} ({{ u.role }})</span>
              </td>
              <td>
                <button
                  type="button"
                  class="status-pill"
                  :class="{ 'status-pill--active': u.active }"
                  :disabled="togglingUserId === u.id || authStore.user?.username === u.username"
                  @click="toggleUserActive(u)"
                >
                  <span class="status-pill__dot" />
                  <span>{{ u.active ? '啟用中' : '已停用' }}</span>
                </button>
              </td>
              <td class="users-table__time">
                {{ new Date(u.updatedAt).toLocaleString('zh-TW') }}
              </td>
              <td>
                <div class="users-table__actions">
                  <button type="button" class="users-table__edit-btn" @click="openEditUserModal(u)">
                    編輯 / 重設密碼
                  </button>
                  <button
                    v-if="authStore.user?.username !== u.username && u.username !== 'admin'"
                    type="button"
                    class="users-table__del-btn"
                    @click="deleteUser(u)"
                  >
                    刪除
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- 新增 / 編輯角色 Modal -->
    <Teleport to="body">
      <div v-if="roleModalOpen" class="rbac-modal" @click.self="roleModalOpen = false">
        <div class="rbac-modal__dialog" role="dialog" aria-modal="true">
          <header class="rbac-modal__header">
            <h2>{{ editingRoleId === null ? '新增自訂角色' : '編輯角色資訊' }}</h2>
            <button type="button" class="rbac-modal__close" @click="roleModalOpen = false">✕</button>
          </header>

          <form class="rbac-modal__body" @submit.prevent="submitRoleModal">
            <div class="rbac-modal__grid">
              <div class="rbac-modal__field">
                <label class="rbac-modal__label">角色代碼（英文大寫與底線）*</label>
                <input
                  v-model="roleForm.code"
                  type="text"
                  required
                  :disabled="editingRoleId !== null"
                  class="rbac-modal__input"
                  placeholder="例如：CASHIER"
                />
              </div>
              <div class="rbac-modal__field">
                <label class="rbac-modal__label">角色名稱 *</label>
                <input
                  v-model="roleForm.name"
                  type="text"
                  required
                  class="rbac-modal__input"
                  placeholder="例如：櫃台收銀員"
                />
              </div>
            </div>

            <div class="rbac-modal__field">
              <label class="rbac-modal__label">職務說明</label>
              <input
                v-model="roleForm.description"
                type="text"
                class="rbac-modal__input"
                placeholder="簡述此角色的日常操作範圍"
              />
            </div>

            <div class="rbac-modal__field">
              <label class="rbac-modal__label">勾選初始權限</label>
              <div class="rbac-modal__perm-grid">
                <label
                  v-for="perm in permissions"
                  :key="perm.id"
                  class="rbac-modal__perm-item"
                >
                  <input
                    type="checkbox"
                    :checked="roleForm.permissionCodes.includes(perm.code)"
                    @change="toggleModalRolePermission(perm.code)"
                  />
                  <span>{{ perm.name }}</span>
                </label>
              </div>
            </div>

            <p v-if="roleFormError" class="rbac-page__alert rbac-page__alert--error">{{ roleFormError }}</p>

            <footer class="rbac-modal__footer">
              <button type="button" class="rbac-modal__cancel" @click="roleModalOpen = false">取消</button>
              <button type="submit" class="rbac-modal__save" :disabled="savingRoleModal">
                {{ savingRoleModal ? '儲存中...' : '確認儲存' }}
              </button>
            </footer>
          </form>
        </div>
      </div>
    </Teleport>

    <!-- 新增 / 編輯員工帳號 Modal -->
    <Teleport to="body">
      <div v-if="userModalOpen" class="rbac-modal" @click.self="userModalOpen = false">
        <div class="rbac-modal__dialog" role="dialog" aria-modal="true">
          <header class="rbac-modal__header">
            <h2>{{ editingUser === null ? '新增員工帳號' : `編輯員工：@${editingUser.username}` }}</h2>
            <button type="button" class="rbac-modal__close" @click="userModalOpen = false">✕</button>
          </header>

          <form class="rbac-modal__body" @submit.prevent="submitUserModal">
            <div v-if="editingUser === null" class="rbac-modal__field">
              <label class="rbac-modal__label">登入帳號 *</label>
              <input
                v-model="userForm.username"
                type="text"
                required
                class="rbac-modal__input"
                placeholder="3~50 碼英數字，例如 staff01"
              />
            </div>

            <div class="rbac-modal__grid">
              <div class="rbac-modal__field">
                <label class="rbac-modal__label">員工顯示名稱 *</label>
                <input
                  v-model="userForm.displayName"
                  type="text"
                  required
                  class="rbac-modal__input"
                  placeholder="例如：王小美"
                />
              </div>

              <div class="rbac-modal__field">
                <label class="rbac-modal__label">指派角色 *</label>
                <select v-model="userForm.role" class="rbac-modal__input">
                  <option v-for="r in roles" :key="r.id" :value="r.code">
                    {{ r.name }} ({{ r.code }})
                  </option>
                </select>
              </div>
            </div>

            <div class="rbac-modal__field">
              <label class="rbac-modal__label">
                {{ editingUser === null ? '登入密碼（至少 6 碼）*' : '重設密碼（不修改請留空）' }}
              </label>
              <input
                v-model="userForm.password"
                type="password"
                :required="editingUser === null"
                class="rbac-modal__input"
                placeholder="請輸入密碼"
              />
            </div>

            <label class="rbac-modal__checkbox">
              <input
                v-model="userForm.active"
                type="checkbox"
                :disabled="editingUser?.username === authStore.user?.username"
              />
              <span>允許此帳號登入後台</span>
            </label>

            <p v-if="userFormError" class="rbac-page__alert rbac-page__alert--error">{{ userFormError }}</p>

            <footer class="rbac-modal__footer">
              <button type="button" class="rbac-modal__cancel" @click="userModalOpen = false">取消</button>
              <button type="submit" class="rbac-modal__save" :disabled="savingUserModal">
                {{ savingUserModal ? '儲存中...' : '確認儲存' }}
              </button>
            </footer>
          </form>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style lang="scss" scoped>
.rbac-page {
  display: flex;
  flex-direction: column;
  gap: $space-lg;

  &__header {
    @include flex-between;
    flex-wrap: wrap;
    gap: $space-md;
  }

  &__title {
    font-size: 1.55rem;
    font-weight: 700;
  }

  &__subtitle {
    font-size: 0.88rem;
    color: $color-ink-secondary;
  }

  &__primary-btn {
    @include button-primary;
  }

  &__tabs {
    display: flex;
    gap: $space-xs;
    border-bottom: 1px solid $color-border;
    padding-bottom: $space-xs;
  }

  &__tab {
    padding: 9px 18px;
    border: 1px solid transparent;
    border-radius: $radius-sm;
    background: transparent;
    color: $color-ink-secondary;
    font-weight: 700;
    font-size: 0.92rem;
    cursor: pointer;

    &:hover {
      background-color: $color-surface-muted;
      color: $color-ink;
    }

    &--active {
      background-color: $color-ink;
      color: #ffffff;

      &:hover {
        background-color: $color-ink;
        color: #ffffff;
      }
    }
  }

  &__alert {
    padding: $space-sm $space-md;
    border-radius: $radius-sm;
    font-weight: 600;
    font-size: 0.9rem;

    &--error {
      background-color: $color-danger-bg;
      color: $color-danger;
    }

    &--success {
      background-color: $color-ready-bg;
      color: $color-ready;
    }
  }

  &__loading {
    @include card-surface;
    padding: $space-2xl;
    text-align: center;
    color: $color-ink-muted;
  }
}

.matrix-card,
.users-card {
  @include card-surface;
  overflow-x: auto;
}

.matrix-table {
  width: 100%;
  border-collapse: collapse;
  min-width: 820px;

  th,
  td {
    padding: $space-sm $space-md;
    border-bottom: 1px solid $color-border;
    vertical-align: middle;
  }

  thead th {
    background-color: $color-bg;
    vertical-align: top;
    text-align: left;
  }

  &__perm-col {
    width: 300px;
    font-size: 0.85rem;
    color: $color-ink-secondary;
  }

  &__role-col {
    min-width: 150px;
    border-left: 1px solid $color-border;
  }

  &__group-row td {
    background-color: $color-surface-muted;
    color: $color-ink;
    font-size: 0.82rem;
    font-weight: 700;
    letter-spacing: 0.04em;
    padding: 8px $space-md;
  }

  &__check-cell {
    text-align: center;
    border-left: 1px solid $color-border;
  }

  &__foot-label {
    font-size: 0.82rem;
    color: $color-ink-muted;
    background-color: $color-bg;
  }

  &__save-cell {
    text-align: center;
    border-left: 1px solid $color-border;
    background-color: $color-bg;
  }

  &__save-btn {
    @include button-secondary;
    width: 100%;
    padding: 7px 10px;
    font-size: 0.8rem;

    &--dirty {
      background-color: $color-primary;
      border-color: $color-primary;
      color: #ffffff;

      &:hover:not(:disabled) {
        background-color: $color-primary-dark;
      }
    }
  }
}

.role-head {
  display: flex;
  flex-direction: column;
  gap: 4px;

  &__title-row {
    display: flex;
    align-items: center;
    gap: 6px;
    flex-wrap: wrap;
    font-size: 0.94rem;
    color: $color-ink;
  }

  &__sys-badge {
    padding: 1px 6px;
    border-radius: $radius-pill;
    background-color: $color-primary-light;
    color: $color-primary-dark;
    font-size: 0.68rem;
    font-weight: 700;
  }

  &__code {
    font-family: $font-mono;
    font-size: 0.74rem;
    color: $color-ink-muted;
  }

  &__desc {
    font-size: 0.75rem;
    font-weight: 400;
    color: $color-ink-secondary;
  }

  &__actions {
    display: flex;
    gap: 6px;
    margin-top: 4px;
  }

  &__mini-btn {
    padding: 2px 8px;
    border: 1px solid $color-border-strong;
    border-radius: $radius-sm;
    background-color: $color-surface;
    color: $color-ink-secondary;
    font-size: 0.72rem;
    font-weight: 600;
    cursor: pointer;

    &:hover {
      border-color: $color-ink;
      color: $color-ink;
    }

    &--danger {
      color: $color-danger;
      border-color: rgba($color-danger, 0.3);

      &:hover {
        background-color: $color-danger-bg;
      }
    }
  }
}

.perm-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;

  &__name {
    font-size: 0.9rem;
    color: $color-ink;
  }

  &__code {
    font-family: $font-mono;
    font-size: 0.74rem;
    color: $color-primary-dark;
  }

  &__desc {
    font-size: 0.78rem;
    color: $color-ink-muted;
  }
}

.matrix-check {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 12px;
  border: 1px solid $color-border-strong;
  border-radius: $radius-pill;
  background-color: $color-surface;
  color: $color-ink-muted;
  font-size: 0.8rem;
  font-weight: 600;
  cursor: pointer;
  user-select: none;

  input {
    accent-color: $color-accent;
  }

  &--checked {
    border-color: rgba($color-accent, 0.4);
    background-color: $color-accent-light;
    color: $color-accent;
  }

  &--locked {
    opacity: 0.75;
    cursor: not-allowed;
  }
}

.users-table {
  width: 100%;
  border-collapse: collapse;
  min-width: 720px;

  th,
  td {
    padding: $space-sm $space-md;
    text-align: left;
    border-bottom: 1px solid $color-border;
  }

  th {
    background-color: $color-bg;
    font-size: 0.82rem;
    color: $color-ink-secondary;
  }

  &__time {
    font-size: 0.82rem;
    color: $color-ink-muted;
  }

  &__actions {
    display: flex;
    gap: $space-xs;
  }

  &__edit-btn {
    @include button-secondary;
    padding: 6px 12px;
    font-size: 0.8rem;
  }

  &__del-btn {
    @include button-danger;
    padding: 6px 12px;
    font-size: 0.8rem;
  }
}

.user-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;

  &__self {
    margin-left: 6px;
    padding: 1px 7px;
    border-radius: $radius-pill;
    background-color: $color-primary-light;
    color: $color-primary-dark;
    font-size: 0.72rem;
  }

  &__username {
    font-family: $font-mono;
    font-size: 0.8rem;
    color: $color-ink-muted;
  }

  &__role-chip {
    display: inline-block;
    padding: 3px 10px;
    border-radius: $radius-pill;
    background-color: $color-surface-muted;
    color: $color-ink;
    font-size: 0.82rem;
    font-weight: 600;
  }
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  border: 1px solid $color-border-strong;
  border-radius: $radius-pill;
  background-color: $color-surface-muted;
  color: $color-ink-secondary;
  font-size: 0.8rem;
  font-weight: 600;
  cursor: pointer;

  &:disabled {
    opacity: 0.65;
    cursor: not-allowed;
  }

  &__dot {
    width: 8px;
    height: 8px;
    border-radius: $radius-pill;
    background-color: currentColor;
  }

  &--active {
    border-color: rgba($color-accent, 0.35);
    background-color: $color-accent-light;
    color: $color-accent;
  }
}

.rbac-modal {
  position: fixed;
  inset: 0;
  z-index: $z-modal;
  background-color: rgba(31, 26, 23, 0.56);
  @include flex-center;
  padding: $space-md;

  &__dialog {
    width: 100%;
    max-width: 560px;
    max-height: 90vh;
    background-color: $color-surface;
    border-radius: $radius-lg;
    box-shadow: $shadow-lg;
    display: flex;
    flex-direction: column;
    overflow: hidden;
  }

  &__header {
    @include flex-between;
    padding: $space-md $space-lg;
    border-bottom: 1px solid $color-border;
    background-color: $color-bg;

    h2 {
      font-size: 1.12rem;
    }
  }

  &__close {
    border: none;
    background: transparent;
    font-size: 1.1rem;
    cursor: pointer;
  }

  &__body {
    padding: $space-lg;
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: $space-md;
  }

  &__grid {
    display: grid;
    grid-template-columns: 1fr;
    gap: $space-md;

    @include respond-to(sm) {
      grid-template-columns: 1fr 1fr;
    }
  }

  &__field {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }

  &__label {
    font-size: 0.85rem;
    font-weight: 600;
  }

  &__input {
    @include input-field;
  }

  &__perm-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(175px, 1fr));
    gap: $space-xs;
    padding: $space-sm;
    border: 1px solid $color-border;
    border-radius: $radius-sm;
    background-color: $color-bg;
  }

  &__perm-item {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 0.84rem;
    cursor: pointer;
  }

  &__checkbox {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    font-size: 0.88rem;
    font-weight: 600;
  }

  &__footer {
    display: flex;
    justify-content: flex-end;
    gap: $space-sm;
    padding-top: $space-sm;
    border-top: 1px solid $color-border;
  }

  &__cancel {
    @include button-secondary;
  }

  &__save {
    @include button-primary;
  }
}
</style>
