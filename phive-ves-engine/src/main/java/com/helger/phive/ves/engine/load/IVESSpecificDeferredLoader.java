/*
 * Copyright (C) 2023-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.ves.engine.load;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.diagnostics.error.list.ErrorList;

/**
 * Internal helper interface
 *
 * @author Philip Helger
 */
@FunctionalInterface
interface IVESSpecificDeferredLoader
{
  /**
   * Load a required VES on first use.
   *
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return The loaded VES object. May be <code>null</code> if loading failed.
   */
  @Nullable
  LoadedVES deferredLoad (@NonNull ErrorList aErrorList);
}
