/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phive.api.execute;

import java.time.Clock;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.phive.api.validity.IValidityDeterminator;

/**
 * The settings of a single validation run, that are passed to all validation executors. This is the
 * counterpart of the immutable executors, that contain the settings of the rules.
 *
 * @param locale
 *        The locale to use for error messages if applicable. May be <code>null</code> in which case
 *        the system default locale is used.
 * @param clock
 *        The clock that defines the current date and time of the validation, e.g. for
 *        <code>fn:current-date()</code> in Schematron. May be <code>null</code> to use the system
 *        clock. If an executor defines its own time zone (like the time zone of the rules), the
 *        instant of this clock is used in that time zone. Use e.g. {@link Clock#fixed} for a
 *        reproducible validation.
 * @param validityDeterminator
 *        The validity determinator that decides on the validity of the errors of an executed
 *        validation layer. May not be <code>null</code>.
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public record ValidationContext (@Nullable Locale locale,
                                 @Nullable Clock clock,
                                 @NonNull IValidityDeterminator validityDeterminator)
{
  public ValidationContext
  {
    ValueEnforcer.notNull (validityDeterminator, "ValidityDeterminator");
  }

  /**
   * @param aLocale
   *        The new locale to use. May be <code>null</code>.
   * @return A new context with the provided locale. Never <code>null</code>.
   */
  @NonNull
  public ValidationContext withLocale (@Nullable final Locale aLocale)
  {
    return new ValidationContext (aLocale, clock, validityDeterminator);
  }

  /**
   * @param aClock
   *        The new clock to use. May be <code>null</code>.
   * @return A new context with the provided clock. Never <code>null</code>.
   */
  @NonNull
  public ValidationContext withClock (@Nullable final Clock aClock)
  {
    return new ValidationContext (locale, aClock, validityDeterminator);
  }

  /**
   * @param aValidityDeterminator
   *        The new validity determinator to use. May not be <code>null</code>.
   * @return A new context with the provided validity determinator. Never <code>null</code>.
   */
  @NonNull
  public ValidationContext withValidityDeterminator (@NonNull final IValidityDeterminator aValidityDeterminator)
  {
    return new ValidationContext (locale, clock, aValidityDeterminator);
  }

  /**
   * @return A new context with the system default locale, the system clock and the default validity
   *         determinator. Never <code>null</code>.
   * @see IValidityDeterminator#createDefault()
   */
  @NonNull
  public static ValidationContext createDefault ()
  {
    return new ValidationContext (null, null, IValidityDeterminator.createDefault ());
  }

  /**
   * @param aLocale
   *        The locale to use for error messages. May be <code>null</code>.
   * @return A new context with the provided locale, the system clock and the default validity
   *         determinator. Never <code>null</code>.
   */
  @NonNull
  public static ValidationContext createDefault (@Nullable final Locale aLocale)
  {
    return new ValidationContext (aLocale, null, IValidityDeterminator.createDefault ());
  }
}
