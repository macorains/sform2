import { computed, getCurrentInstance, inject, ref } from "vue"

// adminApi が {"message": code} で返す共通のエラーコード
const errorMessages = {
    USER_LIMIT_EXCEEDED: 'グループのユーザー数が上限に達しているため、ユーザーを追加できません',
    FORM_LIMIT_EXCEEDED: 'グループのフォーム数が上限に達しているため、フォームを作成できません',
    ALREADY_EXISTS: '既に登録されているメールアドレスです',
    INVALID_ROLE: 'ロールが不正です',
    CANNOT_DELETE_SELF: '自分自身は削除できません',
    CANNOT_DEMOTE_LAST_ADMIN: 'グループの管理者があなただけのため、管理者以外のロールに変更できません。先に他の管理者を登録してください',
    NOT_FOUND: '対象が見つかりません（他のグループに属しているか、削除されています）',
    FORBIDDEN: 'この操作を行う権限がありません'
}

export const toMessage = (error) => {
    const response = error.response
    if (!response) return '通信エラーが発生しました'
    const data = response.data
    if (data?.message) return errorMessages[data.message] || data.message
    // Play のエラーページ等の HTML はそのまま表示しない
    if (typeof data === 'string' && data && !data.trimStart().startsWith('<')) return data
    return `エラーが発生しました (HTTP ${response.status})`
}

/**
 * API 呼び出し用 composable。
 * - 認証切れ(401)は axios の interceptor がログイン画面へ遷移させるので、ここでは何もしない
 * - errorCallback を省略した場合はエラーモーダルで通知する
 * - loading はこの composable を使うコンポーネントごとに、実行中リクエストがある間 true
 */
export function useHttpRequest() {
    const instance = getCurrentInstance()
    const $http = instance.appContext.config.globalProperties.$http
    const showError = inject("showError", null)

    const pendingCount = ref(0)
    const loading = computed(() => pendingCount.value > 0)

    const run = (request, callback, errorCallback) => {
        pendingCount.value++
        return request
            .then(response => {
                if (callback) callback(response)
            })
            .catch(error => {
                if (error.response?.status === 401) return
                if (errorCallback) {
                    errorCallback(error)
                } else if (showError) {
                    showError(toMessage(error))
                } else {
                    console.error(error)
                }
            })
            .finally(() => {
                pendingCount.value--
            })
    }

    const requestGet = (url, callback, errorCallback) =>
        run($http.get(url), callback, errorCallback)

    const requestPost = (url, data, callback, errorCallback) =>
        run($http.post(url, data), callback, errorCallback)

    const requestDelete = (url, callback, errorCallback) =>
        run($http.delete(url), callback, errorCallback)

    return {
        requestGet,
        requestPost,
        requestDelete,
        loading
    }
}
