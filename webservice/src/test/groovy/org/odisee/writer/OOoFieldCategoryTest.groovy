package org.odisee.writer

// id: ADR-0002

import groovy.test.GroovyTestCase

class OOoFieldCategoryTest extends GroovyTestCase {

    void testToFqsenAddsTheSetExpressionPrefixOnce() {
        String qualified = 'com.sun.star.text.FieldMaster.SetExpression.Counter'

        assertEquals(qualified, OOoFieldCategory.toFqsen('Counter'))
        assertEquals(qualified, OOoFieldCategory.toFqsen(qualified))
    }

}
