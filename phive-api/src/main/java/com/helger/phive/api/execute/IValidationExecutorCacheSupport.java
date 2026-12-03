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

import org.jspecify.annotations.NonNull;

import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.api.source.IValidationSource;

/**
 * Interface for validation executors that support caching of their validation artefact. Each
 * implementation of {@link IValidationExecutor} is free to also implement this interface.
 *
 * @author Philip Helger
 * @param <SOURCETYPE>
 *        The validation source type to be used. Since 13.0.0
 * @since 3.1.1
 */
public interface IValidationExecutorCacheSupport <SOURCETYPE extends IValidationSource> extends
                                                 IValidationExecutor <SOURCETYPE>
{
  /** By default caching should be enabled. */
  boolean DEFAULT_CACHE = true;

  /**
   * @return <code>true</code> if caching is enabled, <code>false</code> if not.
   */
  boolean isCacheArtefact ();

  /**
   * Get a variant of this executor with caching enabled or disabled.
   *
   * @param bCacheArtefact
   *        <code>true</code> to enable caching, <code>false</code> to disable it.
   * @return This object if the flag is unchanged, a new executor otherwise. Never
   *         <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  IValidationExecutorCacheSupport <SOURCETYPE> getWithCacheArtefact (boolean bCacheArtefact);

  /**
   * If caching of this artefact is enabled, ensure it is in the cache.
   *
   * @since 7.1.1
   */
  void ensureItemIsInCache ();
}
