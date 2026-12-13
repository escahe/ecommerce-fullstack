import { combineReducers, configureStore, createListenerMiddleware } from '@reduxjs/toolkit'

import { api } from '../api/api'
import { authReducer, loggedOut } from '../features/auth/authSlice'
import { loadAuth, saveAuth } from '../features/auth/authStorage'
import { cartReducer } from '../features/cart/cartSlice'

const rootReducer = combineReducers({
  auth: authReducer,
  cart: cartReducer,
  [api.reducerPath]: api.reducer,
})

export type RootState = ReturnType<typeof rootReducer>

/** Builds a store; tests pass their own state, the app starts from the saved session. */
export function setupStore(preloadedState?: Partial<RootState>) {
  const listener = createListenerMiddleware()
  // Signing out drops every cached response, so the next user never sees the previous one's data.
  listener.startListening({
    actionCreator: loggedOut,
    effect: (_action, { dispatch }) => {
      dispatch(api.util.resetApiState())
    },
  })

  const store = configureStore({
    reducer: rootReducer,
    preloadedState: preloadedState ?? { auth: loadAuth() },
    middleware: (getDefault) => getDefault().prepend(listener.middleware).concat(api.middleware),
  })

  let savedAuth = store.getState().auth
  store.subscribe(() => {
    const auth = store.getState().auth
    if (auth !== savedAuth) {
      savedAuth = auth
      saveAuth(auth)
    }
  })
  return store
}

export type AppStore = ReturnType<typeof setupStore>
export type AppDispatch = AppStore['dispatch']
