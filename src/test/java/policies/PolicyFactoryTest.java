package policies;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PolicyFactoryTest {

    // Verifica la creazione della politica standard.
    @Test
    void testCreateStandardPolicy() {
        Policy policy = PolicyFactory.create(PolicyType.STANDARD);
        assertNotNull(policy);
        assertTrue(policy instanceof StandardPolicy);
        assertEquals(PolicyType.STANDARD, policy.getType());
    }

    // Verifica la creazione della politica ambientale.
    @Test
    void testCreateEnvironmentalPolicy() {
        Policy policy = PolicyFactory.create(PolicyType.ENVIRONMENTAL);
        assertNotNull(policy);
        assertTrue(policy instanceof EnvironmentalPolicy);
        assertEquals(PolicyType.ENVIRONMENTAL, policy.getType());
    }

    // Verifica la creazione della politica industriale.
    @Test
    void testCreateIndustrialPolicy() {
        Policy policy = PolicyFactory.create(PolicyType.INDUSTRIAL);
        assertNotNull(policy);
        assertTrue(policy instanceof IndustrialPolicy);
        assertEquals(PolicyType.INDUSTRIAL, policy.getType());
    }

    // Verifica che un tipo di politica nullo venga rifiutato.
    @Test
    void testCreateWithNullThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> PolicyFactory.create(null));
    }
}