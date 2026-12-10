/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.castlemock.model.core.utility.parser;

import com.castlemock.model.core.utility.parser.expression.BodyJsonPathExpression;
import com.castlemock.model.core.utility.parser.expression.BodyXPathExpression;
import com.castlemock.model.core.utility.parser.expression.Expression;
import com.castlemock.model.core.utility.parser.expression.FakerExpression;
import com.castlemock.model.core.utility.parser.expression.PathParameterExpression;
import com.castlemock.model.core.utility.parser.expression.QueryStringExpression;
import com.castlemock.model.core.utility.parser.expression.RandomBooleanExpression;
import com.castlemock.model.core.utility.parser.expression.RandomDateExpression;
import com.castlemock.model.core.utility.parser.expression.RandomDateTimeExpression;
import com.castlemock.model.core.utility.parser.expression.RandomDecimalExpression;
import com.castlemock.model.core.utility.parser.expression.RandomDoubleExpression;
import com.castlemock.model.core.utility.parser.expression.RandomEmailExpression;
import com.castlemock.model.core.utility.parser.expression.RandomEnumExpression;
import com.castlemock.model.core.utility.parser.expression.RandomFloatExpression;
import com.castlemock.model.core.utility.parser.expression.RandomIntegerExpression;
import com.castlemock.model.core.utility.parser.expression.RandomLongExpression;
import com.castlemock.model.core.utility.parser.expression.RandomPasswordExpression;
import com.castlemock.model.core.utility.parser.expression.RandomStringExpression;
import com.castlemock.model.core.utility.parser.expression.RandomUUIDExpression;
import com.castlemock.model.core.utility.parser.expression.UrlHostExpression;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

/**
 * The expressions that a text can use: each one under its own name.
 */
public class TextParserRegistryTest {

    private static final List<Class<? extends Expression>> ALL = List.of(
            RandomIntegerExpression.class, RandomDoubleExpression.class, RandomLongExpression.class,
            RandomFloatExpression.class, RandomBooleanExpression.class, RandomDateExpression.class,
            RandomStringExpression.class, RandomUUIDExpression.class, RandomEmailExpression.class,
            RandomPasswordExpression.class, RandomDecimalExpression.class, RandomDateTimeExpression.class,
            RandomEnumExpression.class, PathParameterExpression.class, QueryStringExpression.class,
            BodyJsonPathExpression.class, UrlHostExpression.class, BodyXPathExpression.class, FakerExpression.class);

    @Test
    public void testEveryExpressionIsRegisteredUnderItsOwnName() throws Exception {
        final Map<String, Expression> registered = TextParser.registered();
        for (final Class<? extends Expression> expression : ALL) {
            final String identifier = (String) expression.getField("IDENTIFIER").get(null);
            Assertions.assertNotNull(registered.get(identifier), identifier + " is not registered");
            Assertions.assertSame(expression, registered.get(identifier).getClass(), identifier + " is answered by another expression");
            Assertions.assertTrue(registered.get(identifier).match(identifier), identifier);
        }
        Assertions.assertEquals(ALL.size(), registered.size(), "an expression is registered that this test does not know: " + registered.keySet());
    }

    @Test
    public void testRandomPasswordIsATextOfLettersAndDigits() {
        final TextParser parser = new TextParser();
        for (int index = 0; index < 50; index++) {
            final String password = parser.parse("${RANDOM_PASSWORD()}").orElseThrow();
            Assertions.assertTrue(password.matches("[A-Za-z0-9]{5,14}"), password);
        }
        Assertions.assertTrue(parser.parse("${RANDOM_PASSWORD(min=20, max=1)}").orElseThrow().matches("[A-Za-z0-9]{20}"));
    }

    @Test
    public void testRandomDecimalIsAFractionBetweenZeroAndOne() {
        final TextParser parser = new TextParser();
        for (int index = 0; index < 50; index++) {
            final float decimal = Float.parseFloat(parser.parse("${RANDOM_DECIMAL()}").orElseThrow());
            Assertions.assertTrue(decimal >= 0 && decimal < 1, String.valueOf(decimal));
        }
    }
}
