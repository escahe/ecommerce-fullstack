/**
 * Shared kernel: base domain exceptions, web error handling, request tracing and
 * security configuration used by every business module. Any module may depend on
 * it; it must not depend on any business module (enforced by {@code ModuleBoundariesTest}).
 */
package com.ecommerce.shared;
