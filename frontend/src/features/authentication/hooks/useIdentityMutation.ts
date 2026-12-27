import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { problemMessage } from '@/core/api/axiosClient'
import { toast } from '@/core/hooks/useToast'

/** Mutation on users/roles: toast + refresh every identity query of the current school. */
export function useIdentityMutation<TVariables, TResult>(mutationFn: (variables: TVariables) => Promise<TResult>, successKey = 'common.saved') {
  const queryClient = useQueryClient()
  const { t } = useTranslation()
  return useMutation({
    mutationFn,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['identity'] })
      toast.success(t(successKey))
    },
    onError: (error) => toast.error(problemMessage(error, t('common.failed'))),
  })
}
