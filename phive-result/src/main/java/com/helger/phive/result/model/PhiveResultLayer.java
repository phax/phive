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
package com.helger.phive.result.model;

import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.phive.api.validity.EExtendedValidity;

/**
 * The result of a single validation layer.
 *
 * @param validity
 *        The validity of the layer. May not be <code>null</code>.
 * @param artifactType
 *        The ID of the validation type of the artefact. May not be <code>null</code>.
 * @param artifactPathType
 *        The type of the artefact path (see the <code>ARTIFACT_PATH_TYPE_...</code> constants of
 *        {@link com.helger.phive.result.CPhiveResult}). May be <code>null</code>.
 * @param artifactPath
 *        The path of the artefact. May not be <code>null</code>.
 * @param items
 *        The errors of the layer. May not be <code>null</code>. An unmodifiable copy is stored.
 * @param durationMS
 *        The duration of the layer in milliseconds.
 * @author Philip Helger
 * @since 13.0.0
 */
@NotThreadSafe
public record PhiveResultLayer (@NonNull EExtendedValidity validity,
                                @NonNull String artifactType,
                                @Nullable String artifactPathType,
                                @NonNull String artifactPath,
                                @NonNull List <PhiveResultItem> items,
                                @Nonnegative long durationMS)
{
  public PhiveResultLayer
  {
    ValueEnforcer.notNull (validity, "Validity");
    ValueEnforcer.notNull (artifactType, "ArtifactType");
    ValueEnforcer.notNull (artifactPath, "ArtifactPath");
    items = List.copyOf (items);
    ValueEnforcer.isGE0 (durationMS, "DurationMS");
  }
}
