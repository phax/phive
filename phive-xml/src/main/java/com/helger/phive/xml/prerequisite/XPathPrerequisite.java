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
package com.helger.phive.xml.prerequisite;

import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpression;
import javax.xml.xpath.XPathExpressionException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.w3c.dom.Node;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.string.StringHelper;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.xml.XMLHelper;
import com.helger.xml.namespace.IIterableNamespaceContext;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.xpath.XPathHelper;

/**
 * An XPath expression that must evaluate to <code>true</code> for a validation executor to be
 * applied. If it evaluates to <code>false</code>, the validation layer does not apply to the
 * document. It is always evaluated on the document that is validated (the owner document of the
 * provided node); for a partial source this is the standalone document of the part.
 * <p>
 * The XPath is stored as a String plus a copy of the namespace context, and a new
 * {@link XPathExpression} is compiled per evaluation, because {@link XPathExpression} is not
 * thread-safe.
 *
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public final class XPathPrerequisite
{
  private final String m_sXPath;
  private final MapBasedNamespaceContext m_aNamespaceContext;

  /**
   * Constructor
   *
   * @param sXPath
   *        The XPath expression that must evaluate to a boolean. May neither be <code>null</code>
   *        nor empty.
   * @param aNamespaceContext
   *        The namespace context to resolve the prefixes of the XPath expression. A copy is stored.
   *        May be <code>null</code> if the XPath expression uses no namespace prefixes.
   * @throws IllegalArgumentException
   *         if the XPath expression cannot be compiled, e.g. because it uses a namespace prefix
   *         that is not mapped
   */
  public XPathPrerequisite (@NonNull @Nonempty final String sXPath,
                            @Nullable final IIterableNamespaceContext aNamespaceContext)
  {
    ValueEnforcer.notEmpty (sXPath, "XPath");
    m_sXPath = sXPath;
    m_aNamespaceContext = aNamespaceContext == null ? null : new MapBasedNamespaceContext (aNamespaceContext);

    // Compile once, to detect errors early
    _createXPathExpression ();
  }

  @NonNull
  private XPathExpression _createXPathExpression ()
  {
    // Without a namespace context, the JDK XPath silently resolves unknown prefixes to no
    // namespace,
    // so that the expression never matches. An empty namespace context makes it fail instead.
    return XPathHelper.createNewXPathExpression (m_aNamespaceContext != null ? m_aNamespaceContext
                                                                             : new MapBasedNamespaceContext (),
                                                 m_sXPath);
  }

  /**
   * @return The XPath expression. Neither <code>null</code> nor empty.
   */
  @NonNull
  @Nonempty
  public String getXPath ()
  {
    return m_sXPath;
  }

  /**
   * @return A copy of the namespace context. May be <code>null</code>.
   */
  @Nullable
  @ReturnsMutableCopy
  public MapBasedNamespaceContext getNamespaceContext ()
  {
    return m_aNamespaceContext == null ? null : m_aNamespaceContext.getClone ();
  }

  /**
   * Evaluate the prerequisite on the document of the provided node.
   *
   * @param aNode
   *        The node that is validated. The XPath expression is evaluated on its owner document. May
   *        not be <code>null</code>.
   * @return <code>true</code> if the prerequisite is fulfilled, <code>false</code> if not.
   * @throws XPathExpressionException
   *         If the expression cannot be evaluated
   */
  public boolean isFulfilled (@NonNull final Node aNode) throws XPathExpressionException
  {
    ValueEnforcer.notNull (aNode, "Node");

    // A new expression per evaluation - thread-safe
    final XPathExpression aXE = _createXPathExpression ();
    final Boolean aResult = (Boolean) aXE.evaluate (XMLHelper.getOwnerDocument (aNode), XPathConstants.BOOLEAN);
    return aResult.booleanValue ();
  }

  @Override
  public boolean equals (final Object o)
  {
    if (o == this)
      return true;
    if (o == null || !getClass ().equals (o.getClass ()))
      return false;
    final XPathPrerequisite rhs = (XPathPrerequisite) o;
    return m_sXPath.equals (rhs.m_sXPath) && EqualsHelper.equals (m_aNamespaceContext, rhs.m_aNamespaceContext);
  }

  @Override
  public int hashCode ()
  {
    return new HashCodeGenerator (this).append (m_sXPath).append (m_aNamespaceContext).getHashCode ();
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (null).append ("XPath", m_sXPath)
                                       .appendIfNotNull ("NamespaceContext", m_aNamespaceContext)
                                       .getToString ();
  }

  /**
   * Create a prerequisite if an XPath expression is present.
   *
   * @param sXPath
   *        The XPath expression. May be <code>null</code>.
   * @param aNamespaceContext
   *        The namespace context. May be <code>null</code>.
   * @return <code>null</code> if the XPath expression is <code>null</code> or empty.
   * @throws IllegalArgumentException
   *         if the XPath expression cannot be compiled
   */
  @Nullable
  public static XPathPrerequisite createOrNull (@Nullable final String sXPath,
                                                @Nullable final IIterableNamespaceContext aNamespaceContext)
  {
    if (StringHelper.isEmpty (sXPath))
      return null;
    return new XPathPrerequisite (sXPath, aNamespaceContext);
  }
}
