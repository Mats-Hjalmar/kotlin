// This file was generated automatically. See the README.md file
// DO NOT MODIFY IT MANUALLY.

package org.jetbrains.kotlin.buildtools.api.arguments

import kotlin.Boolean
import kotlin.String
import kotlin.jvm.JvmField
import org.jetbrains.kotlin.buildtools.api.KotlinReleaseVersion

/**
 * @since 2.4.0
 */
public interface CommonKlibBasedCompilerKlibArguments : CommonKlibBasedCompilerArguments {
  /**
   * Get the value for option specified by [key] if it was previously [set] or if it has a default value.
   *
   * @return the previously set value for an option
   * @throws IllegalStateException if the option was not set and has no default value
   */
  public operator fun <V> `get`(key: CommonKlibBasedCompilerKlibArgument<V>): V

  /**
   * Check if an option specified by [key] has a value set.
   *
   * Note: trying to read an option (by using [get]) that has not been set will result in an exception.
   *
   * @return true if the option has a value set, false otherwise
   */
  public operator fun contains(key: CommonKlibBasedCompilerKlibArgument<*>): Boolean

  /**
   * An option for configuring [CommonKlibBasedCompilerKlibArguments].
   *
   * @see get
   * @see set    
   */
  public class CommonKlibBasedCompilerKlibArgument<V>(
    public val id: String,
    public val availableSinceVersion: KotlinReleaseVersion,
  )

  /**
   * A builder for [CommonKlibBasedCompilerKlibArguments].
   */
  public interface Builder : CommonKlibBasedCompilerArguments.Builder {
    /**
     * Get the value for option specified by [key] if it was previously [set] or if it has a default value.
     *
     * @return the previously set value for an option
     * @throws IllegalStateException if the option was not set and has no default value
     */
    public operator fun <V> `get`(key: CommonKlibBasedCompilerKlibArgument<V>): V

    /**
     * Set the [value] for option specified by [key], overriding any previous value for that option.
     */
    public operator fun <V> `set`(key: CommonKlibBasedCompilerKlibArgument<V>, `value`: V)

    /**
     * Check if an option specified by [key] has a value set.
     *
     * Note: trying to read an option (by using [get]) that has not been set will result in an exception.
     *
     * @return true if the option has a value set, false otherwise
     */
    public operator fun contains(key: CommonKlibBasedCompilerKlibArgument<*>): Boolean
  }

  public companion object {
    /**
     * Normalize absolute paths in klibs.
     *
     * WARNING: this option is EXPERIMENTAL and it may be changed in the future without notice or may be removed entirely.
     */
    @JvmField
    @ExperimentalCompilerArgument
    public val X_KLIB_NORMALIZE_ABSOLUTE_PATH: CommonKlibBasedCompilerKlibArgument<Boolean> =
        CommonKlibBasedCompilerKlibArgument("X_KLIB_NORMALIZE_ABSOLUTE_PATH", KotlinReleaseVersion(2, 0, 20))

    /**
     * Enable signature uniqueness checks.
     *
     * WARNING: this option is EXPERIMENTAL and it may be changed in the future without notice or may be removed entirely.
     */
    @JvmField
    @ExperimentalCompilerArgument
    public val X_KLIB_ENABLE_SIGNATURE_CLASH_CHECKS: CommonKlibBasedCompilerKlibArgument<Boolean> =
        CommonKlibBasedCompilerKlibArgument("X_KLIB_ENABLE_SIGNATURE_CLASH_CHECKS", KotlinReleaseVersion(2, 0, 20))
  }
}
