package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProjectSetupTest {
    @Test
    void shouldCalculateSumCorrectly() {
        // Arrange
        int first = 2;
        int second = 3;

        // Act
        int result = first + second;

        // Assert
        assertEquals(5, result);
    }

    @Test
    void shouldCalculateBalanceAfterPurchase(){
        int balance = 1500;
        int property = 200;

        int result = balance -  property;

        assertEquals(1300, result);
    }

    @Test
    void shouldHaveEnoughMoneyForPurchase(){
        int balance = 500;
        int price = 300;


        assertTrue(balance >= price);
    }

    @Test
    void shouldNotHaveEnoughMoneyForPurchase(){
        int balance = 100;
        int price = 300;

        assertFalse(balance >= price);
    }
}
