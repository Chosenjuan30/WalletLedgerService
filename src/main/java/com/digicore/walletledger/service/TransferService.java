package com.digicore.walletledger.service;

import com.digicore.walletledger.dto.request.TransferRequest;
import com.digicore.walletledger.dto.response.TransferResponse;

public interface TransferService {

    TransferResponse transfer(TransferRequest request);
}
