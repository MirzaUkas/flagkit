const _globalThis = typeof window === 'undefined' ? global : window
const Project = {
  api: 'http://localhost:8080/api/v1/',
  chargebee: {
    site: '',
  },

  debug: false,

  env: 'dev',

  flagsmith: '',

  flagsmithClientAPI: '',

  flagsmithClientEdgeAPI: '',

  flagsmithClientEventsAPI: '',
  // This is used for Sentry tracking
  maintenance: false,
  plans: {
    scaleUp: {
      annual: 'Scale-Up-v4-USD-Yearly',
      monthly: 'Scale-Up-v4-USD-Monthly',
    },
    startup: { annual: 'startup-annual-v2', monthly: 'startup-v2' },
  },
  useSecureCookies: false,
  ...(_globalThis.projectOverrides || {}),
}
_globalThis.Project = Project
export default Project
