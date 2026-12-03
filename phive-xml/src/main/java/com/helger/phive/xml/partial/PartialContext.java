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
package com.helger.phive.xml.partial;

import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpression;
import javax.xml.xpath.XPathExpressionException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.builder.IBuilder;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.string.StringHelper;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.xml.namespace.IIterableNamespaceContext;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.xpath.XPathHelper;

/**
 * This class defines how the parts of a document are selected, that are validated by
 * {@link ValidationExecutorPartial}: an XPath expression and the optional minimum and maximum
 * number of matching nodes.
 * <p>
 * An {@link XPathExpression} is not thread-safe according to its specification. Therefore the
 * XPath is stored as a String together with a copy of its namespace context and a new
 * {@link XPathExpression} is compiled for every evaluation, so that a context can be used from
 * multiple threads at the same time.
 *
 * @author Philip Helger
 * @since 13.0.0 (was <code>XSDPartialContext</code> in the package <code>.xml.xsd</code>)
 */
@Immutable
public final class PartialContext
{
  private final String m_sXPath;
  private final MapBasedNamespaceContext m_aNamespaceContext;
  private final Integer m_aMinNodeCount;
  private final Integer m_aMaxNodeCount;

  /**
   * Constructor
   *
   * @param sXPath
   *        The XPath expression that selects the parts. May neither be <code>null</code> nor
   *        empty.
   * @param aNamespaceContext
   *        The namespace context used to resolve the prefixes of the XPath expression. A copy is
   *        stored. May be <code>null</code>.
   * @param aMinNodeCount
   *        Minimum node count that must be present. May be <code>null</code> to indicate no minimum
   *        node count is necessary. Must be &ge; 0 if present.
   * @param aMaxNodeCount
   *        Maximum node count that must be present. May be <code>null</code> to indicate no maximum
   *        node count is necessary. Must be &ge; 0 and &ge; the minimum node count if present.
   * @throws IllegalArgumentException
   *         if the XPath expression cannot be compiled or if the node counts are invalid
   */
  public PartialContext (@NonNull @Nonempty final String sXPath,
                         @Nullable final IIterableNamespaceContext aNamespaceContext,
                         @Nullable final Integer aMinNodeCount,
                         @Nullable final Integer aMaxNodeCount)
  {
    ValueEnforcer.notEmpty (sXPath, "XPath");
    if (aMinNodeCount != null)
      ValueEnforcer.isGE0 (aMinNodeCount.intValue (), "MinNodeCount");
    if (aMaxNodeCount != null)
      ValueEnforcer.isGE0 (aMaxNodeCount.intValue (), "MaxNodeCount");
    if (aMinNodeCount != null && aMaxNodeCount != null)
      ValueEnforcer.isTrue (aMinNodeCount.intValue () <= aMaxNodeCount.intValue (),
                            () -> "The minimum node count (" +
                                  aMinNodeCount +
                                  ") may not be greater than the maximum node count (" +
                                  aMaxNodeCount +
                                  ")");
    m_sXPath = sXPath;
    m_aNamespaceContext = aNamespaceContext == null ? null : new MapBasedNamespaceContext (aNamespaceContext);
    m_aMinNodeCount = aMinNodeCount;
    m_aMaxNodeCount = aMaxNodeCount;

    // Compile once, to detect errors early
    XPathHelper.createNewXPathExpression (m_aNamespaceContext, sXPath);
  }

  /**
   * @return The XPath expression that selects the parts. Neither <code>null</code> nor empty.
   */
  @NonNull
  @Nonempty
  public String getXPath ()
  {
    return m_sXPath;
  }

  /**
   * @return A copy of the namespace context used to resolve the prefixes of the XPath expression.
   *         May be <code>null</code>.
   */
  @Nullable
  @ReturnsMutableCopy
  public MapBasedNamespaceContext getNamespaceContext ()
  {
    return m_aNamespaceContext == null ? null : m_aNamespaceContext.getClone ();
  }

  /**
   * Evaluate the XPath expression on the provided node. A new {@link XPathExpression} is compiled
   * for every call, so this method is thread-safe.
   *
   * @param aNode
   *        The node to evaluate the XPath expression on. May not be <code>null</code>.
   * @return The matching nodes. Never <code>null</code>.
   * @throws XPathExpressionException
   *         If the expression cannot be evaluated
   */
  @NonNull
  public NodeList evaluateNodeSet (@NonNull final Node aNode) throws XPathExpressionException
  {
    // A new expression per evaluation - thread-safe
    final XPathExpression aXE = XPathHelper.createNewXPathExpression (m_aNamespaceContext, m_sXPath);
    return (NodeList) aXE.evaluate (aNode, XPathConstants.NODESET);
  }

  public boolean hasMinNodeCount ()
  {
    return m_aMinNodeCount != null;
  }

  /**
   * @return The minimum number of matching nodes. Only valid if {@link #hasMinNodeCount()} is
   *         <code>true</code>.
   */
  public int getMinNodeCount ()
  {
    return m_aMinNodeCount.intValue ();
  }

  public boolean hasMaxNodeCount ()
  {
    return m_aMaxNodeCount != null;
  }

  /**
   * @return The maximum number of matching nodes. Only valid if {@link #hasMaxNodeCount()} is
   *         <code>true</code>.
   */
  public int getMaxNodeCount ()
  {
    return m_aMaxNodeCount.intValue ();
  }

  @Override
  public boolean equals (final Object o)
  {
    if (o == this)
      return true;
    if (o == null || !getClass ().equals (o.getClass ()))
      return false;
    final PartialContext rhs = (PartialContext) o;
    return m_sXPath.equals (rhs.m_sXPath) &&
           EqualsHelper.equals (m_aNamespaceContext, rhs.m_aNamespaceContext) &&
           EqualsHelper.equals (m_aMinNodeCount, rhs.m_aMinNodeCount) &&
           EqualsHelper.equals (m_aMaxNodeCount, rhs.m_aMaxNodeCount);
  }

  @Override
  public int hashCode ()
  {
    return new HashCodeGenerator (this).append (m_sXPath)
                                       .append (m_aNamespaceContext)
                                       .append (m_aMinNodeCount)
                                       .append (m_aMaxNodeCount)
                                       .getHashCode ();
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("XPath", m_sXPath)
                                       .appendIfNotNull ("NamespaceContext", m_aNamespaceContext)
                                       .append ("MinNodeCount", m_aMinNodeCount)
                                       .append ("MaxNodeCount", m_aMaxNodeCount)
                                       .getToString ();
  }

  /**
   * @return A new empty builder. Never <code>null</code>.
   */
  @NonNull
  public static PartialContextBuilder builder ()
  {
    return new PartialContextBuilder ();
  }

  /**
   * @param aSrc
   *        The source object to copy from. May not be <code>null</code>.
   * @return A new builder filled with the values of the provided object. Never <code>null</code>.
   */
  @NonNull
  public static PartialContextBuilder builder (@NonNull final PartialContext aSrc)
  {
    return new PartialContextBuilder (aSrc);
  }

  /**
   * Builder for {@link PartialContext} objects.
   *
   * @author Philip Helger
   */
  @NotThreadSafe
  public static class PartialContextBuilder implements IBuilder <PartialContext>
  {
    private String m_sXPath;
    private IIterableNamespaceContext m_aNamespaceContext;
    private Integer m_aMinNodeCount;
    private Integer m_aMaxNodeCount;

    public PartialContextBuilder ()
    {}

    public PartialContextBuilder (@NonNull final PartialContext aSrc)
    {
      ValueEnforcer.notNull (aSrc, "Src");
      m_sXPath = aSrc.m_sXPath;
      m_aNamespaceContext = aSrc.m_aNamespaceContext;
      m_aMinNodeCount = aSrc.m_aMinNodeCount;
      m_aMaxNodeCount = aSrc.m_aMaxNodeCount;
    }

    /**
     * Set the XPath expression that selects the parts.
     *
     * @param sXPath
     *        The XPath expression. May be <code>null</code>.
     * @param aNamespaceContext
     *        The namespace context used to resolve the prefixes of the XPath expression. May be
     *        <code>null</code>.
     * @return this for chaining
     */
    @NonNull
    public final PartialContextBuilder xpath (@Nullable final String sXPath,
                                              @Nullable final IIterableNamespaceContext aNamespaceContext)
    {
      m_sXPath = sXPath;
      m_aNamespaceContext = aNamespaceContext;
      return this;
    }

    @NonNull
    public final PartialContextBuilder minNodeCount (@Nullable final Integer a)
    {
      m_aMinNodeCount = a;
      return this;
    }

    @NonNull
    public final PartialContextBuilder minNodeCount (@Nonnegative final int n)
    {
      return minNodeCount (Integer.valueOf (n));
    }

    @NonNull
    public final PartialContextBuilder maxNodeCount (@Nullable final Integer a)
    {
      m_aMaxNodeCount = a;
      return this;
    }

    @NonNull
    public final PartialContextBuilder maxNodeCount (@Nonnegative final int n)
    {
      return maxNodeCount (Integer.valueOf (n));
    }

    @NonNull
    public final PartialContextBuilder exactNodeCount (@Nonnegative final int n)
    {
      return minNodeCount (n).maxNodeCount (n);
    }

    @NonNull
    public final PartialContextBuilder noNodeCountConstraint ()
    {
      return minNodeCount ((Integer) null).maxNodeCount ((Integer) null);
    }

    /**
     * @return The new partial context. Never <code>null</code>.
     * @throws IllegalStateException
     *         if the XPath expression is missing or if the node counts are invalid
     * @throws IllegalArgumentException
     *         if the XPath expression cannot be compiled
     */
    @NonNull
    public PartialContext build ()
    {
      if (StringHelper.isEmpty (m_sXPath))
        throw new IllegalStateException ("XPath expression is missing");
      if (m_aMinNodeCount != null && m_aMinNodeCount.intValue () < 0)
        throw new IllegalStateException ("The minimum node count may not be negative");
      if (m_aMaxNodeCount != null && m_aMaxNodeCount.intValue () < 0)
        throw new IllegalStateException ("The maximum node count may not be negative");
      if (m_aMinNodeCount != null &&
          m_aMaxNodeCount != null &&
          m_aMinNodeCount.intValue () > m_aMaxNodeCount.intValue ())
        throw new IllegalStateException ("The minimum node count (" +
                                         m_aMinNodeCount +
                                         ") may not be greater than the maximum node count (" +
                                         m_aMaxNodeCount +
                                         ")");

      return new PartialContext (m_sXPath, m_aNamespaceContext, m_aMinNodeCount, m_aMaxNodeCount);
    }
  }
}
