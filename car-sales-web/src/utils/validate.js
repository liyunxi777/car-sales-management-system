/**
 * 表单校验规则（CLAUDE.md 2.4）。
 *
 * 与后端 JSR-303 注解保持一致：前端校验只为即时反馈，后端仍会二次校验，
 * 规则不同步时以后端为准。
 */

/** 手机号：^1[3-9]\d{9}$ */
export const PHONE_PATTERN = /^1[3-9]\d{9}$/

/** VIN：标准 17 位，不含 I/O/Q */
export const VIN_PATTERN = /^[A-HJ-NPR-Z0-9]{17}$/

/**
 * 密码最小长度。
 *
 * 注意：需求文档与后端 `PasswordUtil` 均未定义密码复杂度规则（仅约定 BCrypt 加密存储、
 * 改密须验原密码），因此前端只做长度兜底，不校验字符组成，以免与后端规则不一致
 * 导致「前端通过、后端拒绝」。后端明确规则后在此处同步收紧。
 */
export const PASSWORD_MIN_LENGTH = 8

/**
 * Element Plus 校验规则工厂。
 * 统一 message 与 trigger，避免各页面重复书写。
 */
export const rules = {
  /** 必填 */
  required: (message = '该项为必填项', trigger = 'blur') => ({
    required: true,
    message,
    trigger
  }),
  /** 手机号 */
  phone: (required = true) => [
    ...(required ? [{ required: true, message: '请输入手机号', trigger: 'blur' }] : []),
    { pattern: PHONE_PATTERN, message: '手机号格式不正确', trigger: 'blur' }
  ],
  /** VIN */
  vin: () => [
    { required: true, message: '请输入 VIN', trigger: 'blur' },
    { pattern: VIN_PATTERN, message: 'VIN 必须为 17 位，且不含字母 I、O、Q', trigger: 'blur' }
  ],
  /** 密码：仅长度兜底，复杂度规则待后端明确后同步 */
  password: () => [
    { required: true, message: '请输入密码', trigger: 'blur' },
    {
      min: PASSWORD_MIN_LENGTH,
      message: `密码长度不能少于 ${PASSWORD_MIN_LENGTH} 位`,
      trigger: 'blur'
    }
  ],
  /** 字符串长度 */
  length: (min, max, message) => ({
    min,
    max,
    message: message || `长度需在 ${min} 到 ${max} 个字符之间`,
    trigger: 'blur'
  }),
  /**
   * 金额：非负、最多两位小数。
   * 金额按字符串处理（CLAUDE.md 2.3），此处只做格式校验，不做数值运算。
   */
  money: (required = true) => [
    ...(required ? [{ required: true, message: '请输入金额', trigger: 'blur' }] : []),
    {
      validator: (_rule, value, callback) => {
        if (value === null || value === undefined || value === '') {
          callback()
          return
        }
        if (!/^\d{1,10}(\.\d{1,2})?$/.test(String(value))) {
          callback(new Error('金额需为非负数，整数部分最多 10 位、小数最多 2 位'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  /** 日期必填 */
  dateRequired: (message = '请选择日期') => ({
    required: true,
    message,
    trigger: 'change'
  })
}
