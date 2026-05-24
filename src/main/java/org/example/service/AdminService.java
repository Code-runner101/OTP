package org.example.service;

import org.example.dao.OtpConfigDao;
import org.example.dao.UserDao;
import org.example.model.OtpConfig;
import org.example.model.User;

import java.util.List;

public class AdminService {
    private final UserDao userDao;
    private final OtpConfigDao otpConfigDao;

    public AdminService(UserDao userDao, OtpConfigDao otpConfigDao) {
        this.userDao = userDao;
        this.otpConfigDao = otpConfigDao;
    }

    public OtpConfig updateOtpConfig(int codeLength, long ttlSeconds) {
        if (codeLength < 4 || codeLength > 12) {
            throw new ServiceException(400, "OTP code length must be between 4 and 12");
        }
        if (ttlSeconds < 30 || ttlSeconds > 86_400) {
            throw new ServiceException(400, "OTP TTL must be between 30 and 86400 seconds");
        }
        return otpConfigDao.update(codeLength, ttlSeconds);
    }

    public List<User> listUsers() {
        return userDao.findNonAdmins();
    }

    public void deleteUser(long id) {
        if (!userDao.deleteNonAdminById(id)) {
            throw new ServiceException(404, "User not found or cannot be deleted");
        }
    }
}
