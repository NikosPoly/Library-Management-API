package com.library.libraryapp.service;

import com.library.libraryapp.dto.book.ScienceBookDTO;
import com.library.libraryapp.model.book.Book;
import com.library.libraryapp.model.book.ScienceBook;
import com.library.libraryapp.repository.BookRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookServiceTest {
    private final BookRepository books = mock(BookRepository.class);
    private final BookService service = new BookService(books);

    @Test
    void creatingAScienceBookPreservesJsonCopyCountAndInitializesAvailability() {
        Book book = JsonMapper.builder().build().readValue("""
                {"type":"ScienceBook", "title":"Optics", "author":"A. Writer", "publicationYear":2024,
                 "isbn":"9780306406157", "totalCopies":4, "fieldOfStudy":"Physics", "editionNumber":2}
                """, Book.class);
        ScienceBook science = assertInstanceOf(ScienceBook.class, book);
        assertEquals(2, science.getEditionNumber());
        assertEquals(4, book.getTotalCopies());

        when(books.save(book)).thenReturn(book);
        assertSame(book, service.createBook(book));

        assertEquals(4, book.getAvailableCopies());
        assertTrue(book.isAvailable());
        verify(books).save(book);
    }

    @Test
    void reducingStockPreservesTheNumberAlreadyOnLoan() {
        ScienceBook book = new ScienceBook();
        book.setTotalCopies(5);
        book.setAvailableCopies(2);
        book.syncAvailable();
        when(books.findById("book")).thenReturn(Optional.of(book));
        ScienceBookDTO patch = new ScienceBookDTO();
        patch.setTotalCopies(3);

        when(books.save(book)).thenReturn(book);
        assertSame(book, service.updateBook("book", patch));

        assertEquals(3, book.getTotalCopies());
        assertEquals(0, book.getAvailableCopies());
        assertFalse(book.isAvailable());
        verify(books).save(book);
    }

    @Test
    void cannotReduceStockBelowTheNumberOfActiveLoans() {
        ScienceBook book = new ScienceBook();
        book.setTotalCopies(5);
        book.setAvailableCopies(2);
        when(books.findById("book")).thenReturn(Optional.of(book));
        ScienceBookDTO patch = new ScienceBookDTO();
        patch.setTotalCopies(2);

        assertThrows(IllegalStateException.class, () -> service.updateBook("book", patch));

        assertEquals(5, book.getTotalCopies());
        assertEquals(2, book.getAvailableCopies());
        verify(books, never()).save(any());
    }
}
