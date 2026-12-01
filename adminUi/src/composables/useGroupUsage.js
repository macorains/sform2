import { computed, ref } from "vue"
import { useHttpRequest } from "@/composables/useHttpRequest.js"

/**
 * ログイン中のグループの利用状況（ユーザー数・フォーム数と上限）。
 * 上限（max_*）が null の場合は無制限。
 * 上限の最終的な判定は adminApi が行う（ここでの判定はボタンの無効化と表示のため）。
 * url はシステム管理者が他グループを見る場合に指定する（関数なら取得のたびに評価する）。
 */
export function useGroupUsage(url = '/group/usage') {
    const { requestGet } = useHttpRequest()
    const usage = ref(null)

    const loadUsage = () => {
        // 取得に失敗しても画面の操作は妨げない（作成時に API 側で上限を確認する）
        requestGet(typeof url === 'function' ? url() : url, response => {
            usage.value = response.data
        }, () => {})
    }

    const reached = (count, max) => max !== null && max !== undefined && count >= max
    const text = (count, max) => max === null || max === undefined ? `${count}` : `${count} / ${max}`

    const userLimitReached = computed(() => !!usage.value && reached(usage.value.user_count, usage.value.max_users))
    const formLimitReached = computed(() => !!usage.value && reached(usage.value.form_count, usage.value.max_forms))
    const userUsageText = computed(() => usage.value ? text(usage.value.user_count, usage.value.max_users) : '')
    const formUsageText = computed(() => usage.value ? text(usage.value.form_count, usage.value.max_forms) : '')

    return {
        usage,
        loadUsage,
        userLimitReached,
        formLimitReached,
        userUsageText,
        formUsageText
    }
}
