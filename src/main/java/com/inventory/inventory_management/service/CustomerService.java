package com.inventory.inventory_management.service;

import com.inventory.inventory_management.dto.CustomerRequest;
import com.inventory.inventory_management.dto.CustomerResponse;
import com.inventory.inventory_management.dto.PageResponse;
import com.inventory.inventory_management.entity.Customer;
import com.inventory.inventory_management.exception.CustomerInUseException;
import com.inventory.inventory_management.exception.CustomerNotFoundException;
import com.inventory.inventory_management.exception.DuplicateEmailException;
import com.inventory.inventory_management.exception.InvalidSortFieldException;
import com.inventory.inventory_management.repository.CustomerRepository;
import com.inventory.inventory_management.repository.OrderRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
public class CustomerService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "name", "email");

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;

    public CustomerService(CustomerRepository customerRepository,
                           OrderRepository orderRepository) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
    }

    public CustomerResponse addCustomer(CustomerRequest request) {

        String email = normalizeEmail(request.email());

        if (customerRepository.existsByEmail(email)) {
            throw new DuplicateEmailException(email);
        }

        Customer customer = new Customer();
        customer.setName(request.name().trim());
        customer.setEmail(email);
        customer.setPhone(request.phone());

        return CustomerResponse.from(customerRepository.save(customer));
    }

    public PageResponse<CustomerResponse> getCustomers(Pageable pageable) {

        pageable.getSort().forEach(order -> {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidSortFieldException(order.getProperty());
            }
        });

        return PageResponse.from(
                customerRepository.findAll(pageable).map(CustomerResponse::from)
        );
    }

    public CustomerResponse getCustomerById(Long id) {
        return CustomerResponse.from(findCustomer(id));
    }

    // Entity lookup for other services (e.g. placing an order)
    public Customer findCustomer(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new CustomerNotFoundException(id));
    }

    public CustomerResponse updateCustomer(Long id, CustomerRequest request) {

        Customer existingCustomer = findCustomer(id);

        String email = normalizeEmail(request.email());

        // Check whether the new email belongs to another customer
        if (!existingCustomer.getEmail().equals(email)
                && customerRepository.existsByEmail(email)) {

            throw new DuplicateEmailException(email);
        }

        existingCustomer.setName(request.name().trim());
        existingCustomer.setEmail(email);
        existingCustomer.setPhone(request.phone());

        return CustomerResponse.from(customerRepository.save(existingCustomer));
    }

    public void deleteCustomer(Long id) {

        if (!customerRepository.existsById(id)) {
            throw new CustomerNotFoundException(id);
        }

        if (orderRepository.existsByCustomer_Id(id)) {
            throw new CustomerInUseException(id);
        }

        customerRepository.deleteById(id);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
