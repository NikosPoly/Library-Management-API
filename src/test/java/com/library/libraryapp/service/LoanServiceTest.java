package com.library.libraryapp.service;

import com.library.libraryapp.dto.LoanDTO;
import com.library.libraryapp.exceptions.ResourceNotFoundException;
import com.library.libraryapp.model.Loan;
import com.library.libraryapp.model.book.ScienceBook;
import com.library.libraryapp.repository.LoanRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoanServiceTest {
    private final LoanRepository loans = mock(LoanRepository.class);
    private final BookService books = mock(BookService.class);
    private final CustomerService customers = mock(CustomerService.class);
    private final LoanService service = new LoanService(loans, books, customers);
    private final Loan loan = new Loan("book", "reader", LocalDate.of(2025, 1, 3), LocalDate.of(2025, 1, 17));

    @Test
    void borrowingTheLastCopyMakesTheBookUnavailable() {
        ScienceBook book = new ScienceBook();
        book.setTotalCopies(1);
        book.setAvailableCopies(1);
        book.syncAvailable();
        when(books.getBookById("book")).thenReturn(book);
        when(loans.save(loan)).thenReturn(loan);

        assertSame(loan, service.createLoan(loan));

        verify(customers).getCustomerById("reader");
        assertEquals(0, book.getAvailableCopies());
        assertFalse(book.isAvailable());
        verify(books).saveBook(book);
        verify(loans).save(loan);
    }

    @Test
    void missingCustomerDoesNotChangeInventoryOrCreateALoan() {
        when(customers.getCustomerById("reader")).thenThrow(new ResourceNotFoundException("missing reader"));

        assertThrows(ResourceNotFoundException.class, () -> service.createLoan(loan));

        verifyNoInteractions(books, loans);
    }

    @Test
    void aBookWithoutAvailableCopiesCannotBeBorrowed() {
        ScienceBook book = new ScienceBook();
        book.setTotalCopies(1);
        when(books.getBookById("book")).thenReturn(book);

        assertThrows(IllegalStateException.class, () -> service.createLoan(loan));

        assertEquals(0, book.getAvailableCopies());
        verify(books, never()).saveBook(any());
        verifyNoInteractions(loans);
    }

    @Test
    void repeatingAReturnOnlyRestoresOneCopy() {
        ScienceBook book = new ScienceBook();
        book.setTotalCopies(1);
        when(loans.findById("loan")).thenReturn(Optional.of(loan));
        when(books.getBookById("book")).thenReturn(book);
        when(loans.save(loan)).thenReturn(loan);
        LoanDTO patch = new LoanDTO();
        patch.setReturned(true);

        service.updateLoan("loan", patch);
        LocalDate returnedOn = loan.getReturnDate();
        assertNotNull(returnedOn);
        service.updateLoan("loan", patch);

        assertTrue(loan.isReturned());
        assertEquals(returnedOn, loan.getReturnDate());
        assertEquals(1, book.getAvailableCopies());
        assertTrue(book.isAvailable());
        verify(books).saveBook(book);
        verify(loans, times(2)).save(loan);
    }

    @Test
    void onlyReturnedLoansCanBeDeleted() {
        when(loans.findById("loan")).thenReturn(Optional.of(loan));

        assertThrows(IllegalStateException.class, () -> service.deleteLoan("loan"));
        verify(loans, never()).deleteById(anyString());

        loan.setReturned(true);
        service.deleteLoan("loan");
        verify(loans).deleteById("loan");
    }
}
