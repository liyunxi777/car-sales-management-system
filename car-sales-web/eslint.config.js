import js from '@eslint/js'
import globals from 'globals'
import pluginVue from 'eslint-plugin-vue'
import prettierConfig from '@vue/eslint-config-prettier'

/**
 * ESLint 扁平配置（对应 CLAUDE.md 2.7：2 空格缩进、单引号、无分号）。
 *
 * 说明：格式化交给 Prettier，ESLint 只负责质量问题（未使用变量、Vue 组件规范等），
 * 通过 `prettierConfig` 关闭与 Prettier 冲突的风格规则。
 * `pluginVue.configs['flat/recommended']` 内部已配置 vue-eslint-parser，无需重复指定。
 */
export default [
  {
    ignores: ['dist/**', 'node_modules/**', '*.config.js']
  },
  js.configs.recommended,
  ...pluginVue.configs['flat/recommended'],
  prettierConfig,
  {
    files: ['**/*.{js,vue}'],
    languageOptions: {
      ecmaVersion: 'latest',
      sourceType: 'module',
      globals: {
        ...globals.browser,
        ...globals.node
      }
    },
    rules: {
      'no-unused-vars': ['warn', { argsIgnorePattern: '^_', varsIgnorePattern: '^_' }],
      // 页面组件多为 index.vue，目录名已表达语义，放宽单词命名限制
      'vue/multi-word-component-names': 'off',
      'vue/require-default-prop': 'off',
      'vue/no-v-html': 'warn'
    }
  }
]
