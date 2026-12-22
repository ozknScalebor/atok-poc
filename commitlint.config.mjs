// Conventional Commits (https://www.conventionalcommits.org). Scopes follow the repository layout.
export default {
  extends: ['@commitlint/config-conventional'],
  rules: {
    'scope-enum': [
      2,
      'always',
      ['contracts', 'simulator', 'server', 'load', 'web', 'mobile', 'android', 'ios', 'ci', 'docs', 'deps', 'deploy'],
    ],
    'body-max-line-length': [0],
  },
};
